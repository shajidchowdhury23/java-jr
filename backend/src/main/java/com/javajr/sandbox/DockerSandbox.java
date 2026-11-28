package com.javajr.sandbox;

import com.javajr.config.ExecutionProperties;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

final class DockerSandbox implements Sandbox {

    private static final Logger log = LoggerFactory.getLogger(DockerSandbox.class);
    private static final Duration SHORT_COMMAND = Duration.ofSeconds(20);

    private final String name;
    private final ExecutionProperties props;
    private final CommandRunner commands;
    private final AtomicBoolean removed = new AtomicBoolean(false);

    DockerSandbox(String name, ExecutionProperties props, CommandRunner commands) {
        this.name = name;
        this.props = props;
        this.commands = commands;
    }

    @Override
    public ExecResult exec(List<String> command, OutputSink sink, Duration timeout) {
        return execute(command, null, null, sink, timeout);
    }

    @Override
    public ExecResult exec(List<String> command, String stdin, OutputSink sink, Duration timeout) {
        return execute(command, stdin, null, sink, timeout);
    }

    @Override
    public ExecResult exec(List<String> command, ProgramInput input, OutputSink sink, Duration timeout) {
        return execute(command, null, input, sink, timeout);
    }

    /**
     * stdinText: sent once, then closed (used to copy the source in). input: kept open, so the user can keep
     * typing while the program runs. With neither, the program gets no input at all.
     */
    private ExecResult execute(List<String> command, String stdinText, ProgramInput input, OutputSink sink,
                               Duration timeout) {
        boolean readsStdin = stdinText != null || input != null;
        Process process;
        try {
            process = new ProcessBuilder(
                    DockerCommands.exec(props.dockerBinary(), name, command, readsStdin)).start();
        } catch (IOException e) {
            throw new SandboxException("Cannot start docker exec", e);
        }

        AtomicBoolean limitHit = new AtomicBoolean(false);
        Thread outPump = pump(process.getInputStream(), StreamType.STDOUT, sink, limitHit);
        Thread errPump = pump(process.getErrorStream(), StreamType.STDERR, sink, limitHit);

        if (input != null) {
            input.attach(process.getOutputStream());
        } else {
            // Send the text (if any) and close, so the command never waits for more.
            try (OutputStream stdin = process.getOutputStream()) {
                if (stdinText != null) {
                    stdin.write(stdinText.getBytes(StandardCharsets.UTF_8));
                }
            } catch (IOException ignored) {
                // The process may already have ended; its exit code tells the story.
            }
        }

        boolean timedOut = false;
        try {
            long deadline = System.nanoTime() + timeout.toNanos();
            try {
                while (!process.waitFor(50, TimeUnit.MILLISECONDS)) {
                    if (limitHit.get()) {
                        break;
                    }
                    if (System.nanoTime() - deadline >= 0) {
                        timedOut = true;
                        break;
                    }
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                kill();
                process.destroyForcibly();
                throw new SandboxException("Interrupted while running the program", e);
            }

            if (timedOut || limitHit.get()) {
                kill();
                process.destroyForcibly();
            }
            try {
                process.waitFor(5, TimeUnit.SECONDS);
                outPump.join(2000);
                errPump.join(2000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        } finally {
            if (input != null) {
                input.close();
            }
        }

        int exitCode = process.isAlive() ? -1 : process.exitValue();
        boolean stoppedByUs = timedOut || limitHit.get() || removed.get();
        if (exitCode != 0 && !stoppedByUs && !isRunning()) {
            throw new SandboxException("The sandbox container disappeared while the command was running");
        }
        return new ExecResult(exitCode, timedOut, limitHit.get());
    }

    @Override
    public boolean wasOomKilled() {
        try {
            CommandResult result = commands.run(
                    DockerCommands.inspectOomKilled(props.dockerBinary(), name), SHORT_COMMAND, null);
            return result.exitCode() == 0 && "true".equals(result.stdout().trim());
        } catch (SandboxException e) {
            return false;
        }
    }

    private boolean isRunning() {
        try {
            CommandResult result = commands.run(
                    DockerCommands.inspectRunning(props.dockerBinary(), name), SHORT_COMMAND, null);
            return result.exitCode() == 0 && "true".equals(result.stdout().trim());
        } catch (SandboxException e) {
            return false;
        }
    }

    @Override
    public void kill() {
        if (!removed.compareAndSet(false, true)) {
            return;
        }
        try {
            commands.run(DockerCommands.remove(props.dockerBinary(), name), SHORT_COMMAND, null);
        } catch (SandboxException e) {
            log.warn("could not remove sandbox container={}", name, e);
        }
    }

    @Override
    public void close() {
        kill();
    }

    private static Thread pump(InputStream stream, StreamType type, OutputSink sink, AtomicBoolean limitHit) {
        return Thread.ofPlatform().daemon().start(() -> {
            try (Reader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
                char[] buffer = new char[4096];
                int read;
                while ((read = reader.read(buffer)) != -1) {
                    if (!sink.accept(type, new String(buffer, 0, read))) {
                        limitHit.set(true);
                        return;
                    }
                }
            } catch (IOException ignored) {
                // Stream closed because the container was removed.
            }
        });
    }
}