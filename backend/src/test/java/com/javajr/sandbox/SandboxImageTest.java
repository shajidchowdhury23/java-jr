package com.javajr.sandbox;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;

@EnabledIf("com.javajr.testsupport.DockerAvailability#imageReady")
class SandboxImageTest {

    @Test
    void theImageContainsAUsableJavacArchive() throws Exception {
        // -Xshare:on makes the JVM fail instead of quietly ignoring an unusable archive.
        Process process = new ProcessBuilder("docker", "run", "--rm", "--read-only", "--network", "none",
                "javajr-sandbox:21", "javac",
                "-J-XX:+UseSerialGC", "-J-XX:TieredStopAtLevel=1", "-J-Xmx256m",
                "-J-Xshare:on", "-J-XX:SharedArchiveFile=/opt/javac.jsa", "-version")
                .redirectErrorStream(true).start();
        String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8).trim();
        process.waitFor(60, TimeUnit.SECONDS);

        assertEquals(0, process.exitValue(), "The archive is missing or unusable. Rebuild the image. Output: " + output);
        assertTrue(output.contains("javac"), output);
    }
}