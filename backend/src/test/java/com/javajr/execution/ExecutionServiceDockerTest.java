package com.javajr.execution;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.javajr.dto.ExecutionResponse;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = {
        "javajr.execution.timeout-ms=3000",
        "javajr.execution.max-output-bytes=20000"
})
@EnabledIf("dockerReady")
class ExecutionServiceDockerTest {

    @Autowired
    private ExecutionService service;

    static boolean dockerReady() {
        try {
            Output result = run("docker", "image", "inspect", "javajr-sandbox:21");
            if (result.exit() != 0) {
                System.out.println("DOCKER CHECK: exit code " + result.exit() + " -> " + result.text());
            }
            return result.exit() == 0;
        } catch (Exception e) {
            System.out.println("DOCKER CHECK FAILED: " + e);
            return false;
        }
    }

    private record Output(int exit, String text) {
    }

    private static Output run(String... command) throws Exception {
        Process process = new ProcessBuilder(command).redirectErrorStream(true).start();
        String text = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8).trim();
        process.waitFor(30, TimeUnit.SECONDS);
        return new Output(process.exitValue(), text);
    }

    private ExecutionResponse runToEnd(String code) throws Exception {
        ExecutionRecord record = service.submit(code, ExecutionMode.RUN);
        return await(record).toResponse();
    }

    private ExecutionRecord await(ExecutionRecord record) throws InterruptedException {
        long deadline = System.currentTimeMillis() + 45_000;
        while (!record.isTerminal() && System.currentTimeMillis() < deadline) {
            Thread.sleep(100);
        }
        assertTrue(record.isTerminal(), "did not finish, status=" + record.getStatus());
        return record;
    }

    @Test
    void runsHelloWorldAndRemovesTheContainer() throws Exception {
        ExecutionRecord record = service.submit("""
                public class Main {
                    public static void main(String[] args) {
                        System.out.println("Hello, Java Jr!");
                    }
                }
                """, ExecutionMode.RUN);
        ExecutionResponse result = await(record).toResponse();

        assertEquals(ExecutionStatus.COMPLETED, result.status());
        assertEquals(0, result.exitCode());
        assertTrue(result.stdout().contains("Hello, Java Jr!"));

        Thread.sleep(1500);
        String leftovers = run("docker", "ps", "-a", "--filter", "name=" + record.id(), "--format", "{{.Names}}").text();
        assertEquals("", leftovers, "sandbox container was not removed");
    }

    @Test
    void reportsCompilationErrorsWithPositions() throws Exception {
        ExecutionResponse result = runToEnd("""
                public class Main {
                    public static void main(String[] args) {
                        System.out.println("Hello")
                    }
                }
                """);

        assertEquals(ExecutionStatus.COMPILATION_ERROR, result.status());
        assertEquals(1, result.diagnostics().size());
        assertEquals(3, result.diagnostics().get(0).line());
        assertTrue(result.compilerOutput().contains("';' expected"));
    }

    @Test
    void reportsRuntimeExceptions() throws Exception {
        ExecutionResponse result = runToEnd("""
                public class Main {
                    public static void main(String[] args) {
                        int x = 10 / 0;
                        System.out.println(x);
                    }
                }
                """);

        assertEquals(ExecutionStatus.RUNTIME_ERROR, result.status());
        assertEquals(1, result.exitCode());
        assertTrue(result.stderr().contains("ArithmeticException"));
    }

    @Test
    void stopsInfiniteLoopsWithTheTimeLimit() throws Exception {
        ExecutionResponse result = runToEnd("""
                public class Main {
                    public static void main(String[] args) {
                        while (true) { }
                    }
                }
                """);

        assertEquals(ExecutionStatus.TIMEOUT, result.status());
    }

    @Test
    void stopCancelsARunningProgram() throws Exception {
        ExecutionRecord record = service.submit("""
                public class Main {
                    public static void main(String[] args) {
                        while (true) { }
                    }
                }
                """, ExecutionMode.RUN);

        long deadline = System.currentTimeMillis() + 30_000;
        while (record.getStatus() != ExecutionStatus.RUNNING && System.currentTimeMillis() < deadline) {
            Thread.sleep(50);
        }
        assertEquals(ExecutionStatus.RUNNING, record.getStatus());

        service.stop(record.id());
        await(record);

        assertEquals(ExecutionStatus.CANCELLED, record.getStatus());
    }

    @Test
    void endsProgramsThatPrintTooMuch() throws Exception {
        ExecutionResponse result = runToEnd("""
                public class Main {
                    public static void main(String[] args) {
                        while (true) { System.out.println("xxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxx"); }
                    }
                }
                """);

        assertEquals(ExecutionStatus.OUTPUT_LIMIT, result.status());
    }

    @Test
    void blocksNetworkAccess() throws Exception {
        ExecutionResponse result = runToEnd("""
                public class Main {
                    public static void main(String[] args) {
                        try (var socket = new java.net.Socket("1.1.1.1", 53)) {
                            System.out.println("NETWORK_OPEN");
                        } catch (Exception e) {
                            System.out.println("NETWORK_BLOCKED");
                        }
                    }
                }
                """);

        assertEquals(ExecutionStatus.COMPLETED, result.status());
        assertTrue(result.stdout().contains("NETWORK_BLOCKED"), result.stdout());
    }

    @Test
    void compileOnlyModeDoesNotRun() throws Exception {
        ExecutionRecord record = service.submit("""
                public class Main {
                    public static void main(String[] args) {
                        System.out.println("should not print");
                    }
                }
                """, ExecutionMode.COMPILE);
        ExecutionResponse result = await(record).toResponse();

        assertEquals(ExecutionStatus.COMPLETED, result.status());
        assertEquals("", result.stdout());
        List<ExecutionEvent> events = record.eventsAfter(0);
        assertTrue(events.stream().noneMatch(e -> e.status() == ExecutionStatus.RUNNING));
    }
}