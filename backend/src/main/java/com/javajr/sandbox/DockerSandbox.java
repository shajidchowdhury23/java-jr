package com.javajr.sandbox;

import com.javajr.config.ExecutionProperties;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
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
    public void writeFile(String fileName, String content) {
        CommandResult result = commands.run(
                DockerCommands.writeFile(props.dockerBinary(), name, fileName),
                SHORT_COMMAND,
                content.getBytes(StandardCharsets.UTF_8));
        if (result.timedOut() || result.exitCode() != 0) {
            log.error("writing source failed container={} exit={} stderr={}", name, result.exitCode(), result.stderr());
            throw new SandboxException("Could not copy the source into the sandbox");
        }
    }

    @Override
    public ExecResult exec(List<String> command, OutputSink sink, Duration timeout) {
        Process process;
        try {
            process = new ProcessBuilder(DockerCommands.exec(props.dockerBinary(), name, command)).start();
        } catch (IOException e) {
            throw new SandboxException("Cannot start docker exec", e);
        }
        try {
            process.getOutputStream().close(); // no stdin for now
        } catch (IOException ignored) {
            // nothing to close
        }

        AtomicBoolean limitHit = new AtomicBoolean(false);
        Thread outPump = pump(process.getInputStream(), StreamType.STDOUT, sink, limitHit);
        Thread errPump = pump(process.getErrorStream(), StreamType.STDERR, sink, limitHit);

        long deadline = System.nanoTime() + timeout.toNanos();
        boolean timedOut = false;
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