package com.javajr.sandbox;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.springframework.stereotype.Component;

@Component
public class ProcessCommandRunner implements CommandRunner {

    private static final int MAX_CAPTURE_CHARS = 64 * 1024;

    @Override
    public CommandResult run(List<String> command, Duration timeout, byte[] stdin) {
        Process process;
        try {
            process = new ProcessBuilder(command).start();
        } catch (IOException e) {
            throw new SandboxException("Cannot start command: " + command.get(0), e);
        }

        StringBuilder out = new StringBuilder();
        StringBuilder err = new StringBuilder();
        Thread outThread = capture(process.getInputStream(), out);
        Thread errThread = capture(process.getErrorStream(), err);

        try (OutputStream input = process.getOutputStream()) {
            if (stdin != null) {
                input.write(stdin);
            }
        } catch (IOException ignored) {
            // The process may already have exited; its exit code tells the story.
        }

        boolean finished;
        try {
            finished = process.waitFor(timeout.toMillis(), TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            process.destroyForcibly();
            throw new SandboxException("Interrupted while running a command", e);
        }
        if (!finished) {
            process.destroyForcibly();
        }
        join(outThread);
        join(errThread);

        synchronized (out) {
            synchronized (err) {
                return new CommandResult(finished ? process.exitValue() : -1, out.toString(), err.toString(), !finished);
            }
        }
    }

    private static Thread capture(InputStream stream, StringBuilder target) {
        return Thread.ofPlatform().daemon().start(() -> {
            try (Reader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
                char[] buffer = new char[2048];
                int read;
                while ((read = reader.read(buffer)) != -1) {
                    synchronized (target) {
                        int room = MAX_CAPTURE_CHARS - target.length();
                        if (room > 0) {
                            target.append(buffer, 0, Math.min(read, room));
                        }
                    }
                }
            } catch (IOException ignored) {
                // Stream closed because the process ended.
            }
        });
    }

    private static void join(Thread thread) {
        try {
            thread.join(2000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}