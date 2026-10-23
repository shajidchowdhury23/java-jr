package com.javajr.sandbox;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.javajr.config.ExecutionProperties;
import java.util.List;
import org.junit.jupiter.api.Test;

class DockerCommandsTest {

    private final ExecutionProperties props =
            new ExecutionProperties("docker", "javajr-sandbox:21", 10000, 15000, 262144, 512, 1.0, 128, 4, 8, 600,
                    "/opt/javac.jsa");

    private static boolean hasPair(List<String> command, String flag, String value) {
        int i = command.indexOf(flag);
        return i >= 0 && i + 1 < command.size() && command.get(i + 1).equals(value);
    }

    @Test
    void runCommandEnforcesIsolationAndLimits() {
        List<String> cmd = DockerCommands.run(props, "javajr-123-abc123");

        assertEquals("docker", cmd.get(0));
        assertTrue(hasPair(cmd, "--network", "none"));
        assertTrue(hasPair(cmd, "--memory", "512m"));
        assertTrue(hasPair(cmd, "--memory-swap", "512m"));
        assertTrue(hasPair(cmd, "--cpus", "1.00"));
        assertTrue(hasPair(cmd, "--pids-limit", "128"));
        assertTrue(hasPair(cmd, "--cap-drop", "ALL"));
        assertTrue(hasPair(cmd, "--security-opt", "no-new-privileges"));
        assertTrue(cmd.contains("--read-only"));
        assertTrue(cmd.contains("--rm"));
    }

    @Test
    void rejectsUnsafeContainerNames() {
        assertThrows(IllegalArgumentException.class, () -> DockerCommands.run(props, "bad name; rm -rf /"));
        assertThrows(IllegalArgumentException.class, () -> DockerCommands.remove("docker", "--all"));
    }

    @Test
    void rejectsUnsafeFileAndClassNames() {
        assertThrows(IllegalArgumentException.class, () -> DockerCommands.writeAndCompile("../Evil.java", false, ""));
        assertThrows(IllegalArgumentException.class, () -> DockerCommands.javac("a b.java"));
        assertThrows(IllegalArgumentException.class, () -> DockerCommands.java("Main; rm -rf /"));
    }

    @Test
    void writeAndCompileUsesAConstantScriptAndPassesEverythingElseAsArguments() {
        List<String> cmd = DockerCommands.writeAndCompile("Main.java", false, "");

        assertEquals(List.of("sh", "-c"), cmd.subList(0, 2));
        assertEquals("cat > \"$1\" || exit 97; shift; exec \"$@\"", cmd.get(2));
        assertEquals("sh", cmd.get(3));
        assertEquals("/workspace/Main.java", cmd.get(4));
        assertEquals("javac", cmd.get(5));
        assertEquals("/workspace/Main.java", cmd.get(cmd.size() - 1));
        assertEquals(97, DockerCommands.WRITE_FAILED_EXIT);
    }

    @Test
    void execSendsInputOnlyWhenAskedTo() {
        assertTrue(DockerCommands.exec("docker", "javajr-a", List.of("java"), true).contains("-i"));
        assertFalse(DockerCommands.exec("docker", "javajr-a", List.of("java"), false).contains("-i"));
    }

    @Test
    void javacKeepsDebugInfoAndOptionallyEnablesLint() {
        assertTrue(DockerCommands.javac("Main.java").contains("-g"));
        assertFalse(DockerCommands.javac("Main.java").contains("-Xlint:all"));
        assertTrue(DockerCommands.javac("Main.java", true).contains("-Xlint:all"));
    }

    @Test
    void javacUsesTheClassArchiveOnlyWhenConfigured() {
        List<String> with = DockerCommands.javac("Main.java", false, "/opt/javac.jsa");
        assertTrue(with.contains("-J-XX:SharedArchiveFile=/opt/javac.jsa"));
        assertTrue(with.contains("-J-Xlog:disable"));

        assertFalse(DockerCommands.javac("Main.java", false, "").stream().anyMatch(a -> a.contains("SharedArchiveFile")));
        assertFalse(DockerCommands.javac("Main.java", false, null).stream().anyMatch(a -> a.contains("SharedArchiveFile")));
    }

    @Test
    void rejectsAnUnsafeArchivePath() {
        assertThrows(IllegalArgumentException.class,
                () -> DockerCommands.javac("Main.java", false, "/opt/x.jsa -J-Dbad=1"));
        assertThrows(IllegalArgumentException.class, () -> DockerCommands.javac("Main.java", false, "relative.jsa"));
    }

    @Test
    void acceptsPackageQualifiedClassNames() {
        assertTrue(DockerCommands.java("com.demo.App").contains("com.demo.App"));
    }
}