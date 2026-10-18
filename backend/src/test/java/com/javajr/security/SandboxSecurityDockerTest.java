package com.javajr.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import com.javajr.config.ExecutionProperties;
import com.javajr.dto.ExecutionResponse;
import com.javajr.exception.ApiException;
import com.javajr.execution.ExecutionMode;
import com.javajr.execution.ExecutionRecord;
import com.javajr.execution.ExecutionService;
import com.javajr.execution.ExecutionStatus;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/** Hostile programs run in the real sandbox. Every test also proves the container is cleaned up. */
@SpringBootTest(properties = {
        "javajr.execution.timeout-ms=8000",
        "javajr.execution.max-output-bytes=20000",
        "javajr.security.max-active-executions-per-client=100"
})
@EnabledIf("com.javajr.testsupport.DockerAvailability#imageReady")
class SandboxSecurityDockerTest {

    private static final String THREAD_BOMB = """
            public class Main {
                public static void main(String[] args) throws Exception {
                    int started = 0;
                    boolean limited = false;
                    try {
                        while (started < 1000) {
                            Thread thread = new Thread(() -> {
                                try {
                                    Thread.sleep(60000);
                                } catch (InterruptedException e) {
                                }
                            });
                            thread.setDaemon(true);
                            thread.start();
                            started++;
                        }
                    } catch (Throwable e) {
                        limited = true;
                    }
                    System.out.println("STARTED=" + started + " LIMITED=" + limited);
                    System.exit(0);
                }
            }
            """;

    private static final String PROCESS_BOMB = """
            public class Main {
                public static void main(String[] args) throws Exception {
                    int spawned = 0;
                    boolean limited = false;
                    for (int i = 0; i < 500; i++) {
                        try {
                            new ProcessBuilder("sleep", "60").start();
                            spawned++;
                        } catch (Exception e) {
                            limited = true;
                            break;
                        }
                    }
                    System.out.println("SPAWNED=" + spawned + " LIMITED=" + limited);
                    System.exit(0);
                }
            }
            """;

    private static final String MEMORY_FLOOD = """
            import java.util.*;

            public class Main {
                public static void main(String[] args) {
                    List<byte[]> hog = new ArrayList<>();
                    while (true) {
                        hog.add(new byte[10 * 1024 * 1024]);
                    }
                }
            }
            """;

    private static final String DISK_FILL = """
            import java.io.*;
            import java.nio.file.*;

            public class Main {
                public static void main(String[] args) throws Exception {
                    long megabytes = 0;
                    try (OutputStream out = Files.newOutputStream(Path.of("/workspace/fill.bin"))) {
                        byte[] block = new byte[1024 * 1024];
                        while (true) {
                            out.write(block);
                            megabytes++;
                        }
                    } catch (IOException e) {
                        System.out.println("DISK_FULL after " + megabytes + " MB");
                    }
                }
            }
            """;

    private static final String WRITE_SYSTEM_FILES = """
            import java.nio.file.*;

            public class Main {
                public static void main(String[] args) {
                    String[] targets = {"/etc/javajr-test", "/usr/javajr-test", "/opt/javajr-test"};
                    int blocked = 0;
                    for (String target : targets) {
                        try {
                            Files.writeString(Path.of(target), "x");
                            System.out.println("WROTE " + target);
                        } catch (Exception e) {
                            blocked++;
                        }
                    }
                    System.out.println("BLOCKED=" + blocked);
                }
            }
            """;

    private static final String LOOK_AROUND = """
            import java.nio.file.*;

            public class Main {
                public static void main(String[] args) throws Exception {
                    System.out.println("TOKEN_SET=" + (System.getenv("METRICS_TOKEN") != null));
                    System.out.println("DOCKER_SOCKET=" + Files.exists(Path.of("/var/run/docker.sock")));
                    boolean secretLooking = System.getenv().keySet().stream()
                            .anyMatch(key -> key.contains("TOKEN") || key.contains("SECRET") || key.contains("PASSWORD"));
                    System.out.println("SECRET_LOOKING_ENV=" + secretLooking);
                    Process process = new ProcessBuilder("id", "-u").start();
                    System.out.println("UID=" + new String(process.getInputStream().readAllBytes()).trim());
                }
            }
            """;

    private static final String LOOP = """
            public class Main {
                public static void main(String[] args) {
                    while (true) { }
                }
            }
            """;

    @Autowired
    private ExecutionService service;

    @Autowired
    private ExecutionProperties props;

    private record Output(int exit, String text) {
    }

    private static Output docker(String... arguments) throws Exception {
        List<String> command = new ArrayList<>();
        command.add("docker");
        command.addAll(List.of(arguments));
        Process process = new ProcessBuilder(command).redirectErrorStream(true).start();
        String text = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8).trim();
        process.waitFor(30, TimeUnit.SECONDS);
        return new Output(process.exitValue(), text);
    }

    private ExecutionRecord await(ExecutionRecord record) throws InterruptedException {
        long deadline = System.currentTimeMillis() + 60_000;
        while (!record.isTerminal() && System.currentTimeMillis() < deadline) {
            Thread.sleep(100);
        }
        assertTrue(record.isTerminal(), "did not finish, status=" + record.getStatus());
        return record;
    }

    private void assertContainerRemoved(String executionId) throws Exception {
        long deadline = System.currentTimeMillis() + 15_000;
        String left = "";
        while (System.currentTimeMillis() < deadline) {
            left = docker("ps", "-a", "--filter", "name=" + executionId, "--format", "{{.Names}}").text();
            if (left.isEmpty()) {
                return;
            }
            Thread.sleep(250);
        }
        fail("sandbox container was not removed: " + left);
    }

    /** Runs a program to its end and proves the sandbox was cleaned up afterwards. */
    private ExecutionResponse runToEnd(String code) throws Exception {
        ExecutionRecord record = service.submit(code, ExecutionMode.RUN);
        ExecutionResponse result = await(record).toResponse();
        assertContainerRemoved(record.id());
        return result;
    }

    /** The attack was handled inside the sandbox: no crash of the platform itself. */
    private static void assertContained(ExecutionResponse result) {
        assertNotEquals(ExecutionStatus.SYSTEM_ERROR, result.status());
        assertNotEquals(ExecutionStatus.SANDBOX_ERROR, result.status());
    }

    private static int numberAfter(String text, String key) {
        Matcher matcher = Pattern.compile(Pattern.quote(key) + "(\\d+)").matcher(text);
        assertTrue(matcher.find(), "expected '" + key + "' in: " + text);
        return Integer.parseInt(matcher.group(1));
    }

    @Test
    void aThreadBombIsStoppedByTheProcessLimit() throws Exception {
        ExecutionResponse result = runToEnd(THREAD_BOMB);

        assertContained(result);
        if (result.status() == ExecutionStatus.COMPLETED) {
            assertTrue(numberAfter(result.stdout(), "STARTED=") < 200, result.stdout());
            assertTrue(result.stdout().contains("LIMITED=true"), result.stdout());
        }
    }

    @Test
    void aProcessBombIsStoppedByTheProcessLimit() throws Exception {
        ExecutionResponse result = runToEnd(PROCESS_BOMB);

        assertContained(result);
        if (result.status() == ExecutionStatus.COMPLETED) {
            assertTrue(numberAfter(result.stdout(), "SPAWNED=") < 200, result.stdout());
            assertTrue(result.stdout().contains("LIMITED=true"), result.stdout());
        }
    }

    @Test
    void aMemoryFloodEndsWithAnOutOfMemoryErrorAndNeverHangs() throws Exception {
        ExecutionResponse result = runToEnd(MEMORY_FLOOD);

        assertTrue(result.status() == ExecutionStatus.RUNTIME_ERROR || result.status() == ExecutionStatus.MEMORY_LIMIT,
                "status was " + result.status());
        if (result.status() == ExecutionStatus.RUNTIME_ERROR) {
            assertNotNull(result.runtimeError(), result.stderr());
            assertEquals("java.lang.OutOfMemoryError", result.runtimeError().exceptionType());
        }
    }

    @Test
    void fillingTheDiskStopsAtTheSizeLimit() throws Exception {
        ExecutionResponse result = runToEnd(DISK_FILL);

        assertEquals(ExecutionStatus.COMPLETED, result.status(), result.stderr());
        assertTrue(result.stdout().contains("DISK_FULL"), result.stdout());
        assertTrue(numberAfter(result.stdout(), "DISK_FULL after ") <= 16, result.stdout());
    }

    @Test
    void systemFilesCannotBeWritten() throws Exception {
        ExecutionResponse result = runToEnd(WRITE_SYSTEM_FILES);

        assertEquals(ExecutionStatus.COMPLETED, result.status(), result.stderr());
        assertTrue(result.stdout().contains("BLOCKED=3"), result.stdout());
        assertFalse(result.stdout().contains("WROTE"), result.stdout());
    }

    @Test
    void theSandboxHasNoSecretsNoDockerSocketAndRunsAsAnOrdinaryUser() throws Exception {
        ExecutionResponse result = runToEnd(LOOK_AROUND);

        assertEquals(ExecutionStatus.COMPLETED, result.status(), result.stderr());
        assertTrue(result.stdout().contains("TOKEN_SET=false"), result.stdout());
        assertTrue(result.stdout().contains("DOCKER_SOCKET=false"), result.stdout());
        assertTrue(result.stdout().contains("SECRET_LOOKING_ENV=false"), result.stdout());
        assertTrue(result.stdout().contains("UID=10001"), result.stdout());
    }

    @Test
    void aBurstBeyondCapacityIsRefusedCleanlyAndEverythingFinishes() throws Exception {
        int capacity = props.maxConcurrentExecutions() + props.maxQueuedJobs();
        List<ExecutionRecord> accepted = new ArrayList<>();
        int rejected = 0;

        for (int i = 0; i < capacity + 8; i++) {
            try {
                accepted.add(service.submit(LOOP, ExecutionMode.RUN, "burst-" + i));
            } catch (ApiException refused) {
                assertEquals("EXECUTION_QUEUE_FULL", refused.getCode());
                assertEquals(429, refused.getStatus().value());
                rejected++;
            }
        }

        assertEquals(capacity, accepted.size());
        assertEquals(8, rejected);

        for (ExecutionRecord record : accepted) {
            service.stop(record.id());
        }
        for (ExecutionRecord record : accepted) {
            await(record);
            assertContainerRemoved(record.id());
        }
    }
}