package com.javajr.sandbox;

import com.javajr.config.ExecutionProperties;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Builds every Docker / javac / java command line in ONE place.
 * All commands are argument lists; user input never reaches a shell.
 */
public final class DockerCommands {

    public static final String WORKSPACE = "/workspace";
    public static final String SANDBOX_LABEL = "javajr.sandbox=true";

    private static final Pattern SAFE_NAME = Pattern.compile("^[A-Za-z0-9][A-Za-z0-9_.-]{0,100}$");
    private static final Pattern SAFE_FILE = Pattern.compile("^[A-Za-z_$][A-Za-z0-9_$]{0,100}\\.java$");
    private static final Pattern SAFE_CLASS =
            Pattern.compile("^[A-Za-z_$][A-Za-z0-9_$]*(\\.[A-Za-z_$][A-Za-z0-9_$]*)*$");

    private DockerCommands() {
    }

    public static String containerName(String executionId, long createdEpochSeconds) {
        String name = "javajr-" + createdEpochSeconds + "-" + executionId;
        requireSafeName(name);
        return name;
    }

    /** Starts the long-lived (10 minute) idle container that `docker exec` commands run in. */
    public static List<String> run(ExecutionProperties p, String name) {
        requireSafeName(name);
        String memory = p.maxMemoryMb() + "m";
        return List.of(
                p.dockerBinary(), "run", "-d", "--rm", "--init",
                "--name", name,
                "--label", SANDBOX_LABEL,
                "--network", "none",
                "--memory", memory, "--memory-swap", memory,
                "--cpus", String.format(Locale.ROOT, "%.2f", p.maxCpus()),
                "--pids-limit", String.valueOf(p.maxPids()),
                "--read-only",
                "--tmpfs", WORKSPACE + ":rw,nosuid,nodev,size=16m,mode=1777",
                "--tmpfs", "/tmp:rw,noexec,nosuid,nodev,size=32m,mode=1777",
                "--cap-drop", "ALL",
                "--security-opt", "no-new-privileges",
                "--ulimit", "nofile=1024:1024",
                "--workdir", WORKSPACE,
                p.javaRuntimeImage(), "sleep", "600");
    }

    public static List<String> exec(String docker, String name, List<String> command) {
        requireSafeName(name);
        List<String> full = new ArrayList<>(List.of(docker, "exec", "--workdir", WORKSPACE, name));
        full.addAll(command);
        return full;
    }

    /** Writes stdin into a file. The script is a constant; the file name is validated and passed as $1. */
    public static List<String> writeFile(String docker, String name, String fileName) {
        requireSafeName(name);
        if (!SAFE_FILE.matcher(fileName).matches()) {
            throw new IllegalArgumentException("Unsafe file name");
        }
        return List.of(docker, "exec", "-i", "--workdir", WORKSPACE, name,
                "sh", "-c", "cat > \"$1\"", "sh", WORKSPACE + "/" + fileName);
    }

    public static List<String> remove(String docker, String name) {
        requireSafeName(name);
        return List.of(docker, "rm", "-f", name);
    }

    public static List<String> inspectOomKilled(String docker, String name) {
        requireSafeName(name);
        return List.of(docker, "inspect", "-f", "{{.State.OOMKilled}}", name);
    }



    public static List<String> inspectRunning(String docker, String name) {
        requireSafeName(name);
        return List.of(docker, "inspect", "-f", "{{.State.Running}}", name);
    }



    public static List<String> listSandboxNames(String docker) {
        return List.of(docker, "ps", "-a", "--filter", "label=" + SANDBOX_LABEL, "--format", "{{.Names}}");
    }

    public static List<String> javac(String fileName) {
        return javac(fileName, false);
    }

    /** -g keeps variable names, so null errors name the variable. lint adds all compiler warnings. */
    public static List<String> javac(String fileName, boolean lint) {
        if (!SAFE_FILE.matcher(fileName).matches()) {
            throw new IllegalArgumentException("Unsafe file name");
        }
        List<String> command = new ArrayList<>(List.of("javac",
                "-J-XX:+UseSerialGC", "-J-XX:TieredStopAtLevel=1", "-J-Xmx256m",
                "-proc:none", "-encoding", "UTF-8", "-g"));
        if (lint) {
            command.add("-Xlint:all");
        }
        command.addAll(List.of("-d", WORKSPACE, WORKSPACE + "/" + fileName));
        return List.copyOf(command);
    }

    public static List<String> java(String mainClass) {
        if (!SAFE_CLASS.matcher(mainClass).matches()) {
            throw new IllegalArgumentException("Unsafe class name");
        }
        return List.of("java",
                "-Xss512k", "-XX:MaxRAMPercentage=70", "-XX:+UseSerialGC", "-XX:-UsePerfData",
                "-Dfile.encoding=UTF-8", "-Dstdout.encoding=UTF-8", "-Dstderr.encoding=UTF-8",
                "-cp", WORKSPACE, mainClass);
    }

    private static void requireSafeName(String name) {
        if (!SAFE_NAME.matcher(name).matches()) {
            throw new IllegalArgumentException("Unsafe container name");
        }
    }
}