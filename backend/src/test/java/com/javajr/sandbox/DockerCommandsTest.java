package com.javajr.sandbox;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.javajr.config.ExecutionProperties;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;

class DockerCommandsTest {

    private final ExecutionProperties props =
            new ExecutionProperties("docker", "javajr-sandbox:21", 10000, 15000, 262144, 512, 1.0, 128, 4, 8, 600);

    private static boolean hasPair(List<String> command, String flag, String value) {
        int i = command.indexOf(flag);
        return i >= 0 && i + 1 < command.size() && command.get(i + 1).equals(value);
    }

    @Test
    void runCommandEnforcesIsolationAndLimits() {
        List<String> cmd = DockerCommands.run(props, "javajr-abc123");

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
        assertThrows(IllegalArgumentException.class, () -> DockerCommands.writeFile("docker", "javajr-a", "../Evil.java"));
        assertThrows(IllegalArgumentException.class, () -> DockerCommands.javac("a b.java"));
        assertThrows(IllegalArgumentException.class, () -> DockerCommands.java("Main; rm -rf /"));
    }

    @Test
    void writeFileScriptIsConstantAndFileNameIsAnArgument() {
        List<String> cmd = DockerCommands.writeFile("docker", "javajr-a", "Main.java");
        assertTrue(cmd.contains("cat > \"$1\""));
        assertEquals("/workspace/Main.java", cmd.get(cmd.size() - 1));
    }

    @Test
    void acceptsPackageQualifiedClassNames() {
        assertTrue(DockerCommands.java("com.demo.App").contains("com.demo.App"));
    }

    @Test
    void javacKeepsDebugInfoAndOptionallyEnablesLint() {
        assertTrue(DockerCommands.javac("Main.java").contains("-g"));
        assertFalse(DockerCommands.javac("Main.java").contains("-Xlint:all"));
        assertTrue(DockerCommands.javac("Main.java", true).contains("-Xlint:all"));
    }
}