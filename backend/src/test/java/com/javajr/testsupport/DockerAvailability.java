package com.javajr.testsupport;

import java.util.concurrent.TimeUnit;

public final class DockerAvailability {

    private DockerAvailability() {
    }

    /** True when Docker is running and the sandbox image exists. */
    public static boolean imageReady() {
        try {
            Process process = new ProcessBuilder("docker", "image", "inspect", "javajr-sandbox:21")
                    .redirectErrorStream(true).start();
            process.getInputStream().readAllBytes();
            return process.waitFor(30, TimeUnit.SECONDS) && process.exitValue() == 0;
        } catch (Exception e) {
            return false;
        }
    }
}