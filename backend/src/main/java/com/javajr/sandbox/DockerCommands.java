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
    /** Exit code of the "copy the source, then compile" call when the source could not be written. */
    public static final int WRITE_FAILED_EXIT = 97;

    private static final Pattern SAFE_NAME = Pattern.compile("^[A-Za-z0-9][A-Za-z0-9_.-]{0,100}$");
    private static final Pattern SAFE_FILE = Pattern.compile("^[A-Za-z_$][A-Za-z0-9_$]{0,100}\\.java$");
    private static final Pattern SAFE_CLASS =
            Pattern.compile("^[A-Za-z_$][A-Za-z0-9_$]*(\\.[A-Za-z_$][A-Za-z0-9_$]*)*$");
    private static final Pattern SAFE_PATH = Pattern.compile("^/[A-Za-z0-9_./-]{1,200}$");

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
        return exec(docker, name, command, false);
    }

    /** readsStdin adds -i, so the caller can send input (and must then close it). */
    public static List<String> exec(String docker, String name, List<String> command, boolean readsStdin) {
        requireSafeName(name);
        List<String> full = new ArrayList<>(List.of(docker, "exec"));
        if (readsStdin) {
            full.add("-i");
        }
        full.addAll(List.of("--workdir", WORKSPACE, name));
        full.addAll(command);
        return full;
    }

    /**
     * Copies the source (sent on standard input) into the sandbox and then runs javac, in ONE docker call
     * (every extra call costs about 100 ms). The shell script is a constant; the file name and every javac
     * option are separate arguments, never part of the script. Exit code 97 means the copy failed.
     */
    public static List<String> writeAndCompile(String fileName, boolean lint, String classArchive) {
        requireSafeFile(fileName);
        List<String> command = new ArrayList<>(List.of(
                "sh", "-c", "cat > \"$1\" || exit " + WRITE_FAILED_EXIT + "; shift; exec \"$@\"",
                "sh", WORKSPACE + "/" + fileName));
        command.addAll(javac(fileName, lint, classArchive));
        return List.copyOf(command);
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
        return javac(fileName, false, "");
    }

    public static List<String> javac(String fileName, boolean lint) {
        return javac(fileName, lint, "");
    }

    /**
     * -g keeps variable names, so null errors name the variable. lint adds all compiler warnings.
     * classArchive (optional) is the class-data archive that makes javac start faster; the -J options here
     * must match the ones used to build it in sandbox/Dockerfile.
     */
    public static List<String> javac(String fileName, boolean lint, String classArchive) {
        requireSafeFile(fileName);
        List<String> command = new ArrayList<>(List.of("javac",
                "-J-XX:+UseSerialGC", "-J-XX:TieredStopAtLevel=1", "-J-Xmx256m"));
        if (classArchive != null && !classArchive.isBlank()) {
            if (!SAFE_PATH.matcher(classArchive).matches()) {
                throw new IllegalArgumentException("Unsafe archive path");
            }
            command.add("-J-XX:SharedArchiveFile=" + classArchive);
            // A missing or stale archive is skipped silently instead of printing into the compiler output.
            command.add("-J-Xlog:disable");
        }
        command.addAll(List.of("-proc:none", "-encoding", "UTF-8", "-g"));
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

    private static void requireSafeFile(String fileName) {
        if (!SAFE_FILE.matcher(fileName).matches()) {
            throw new IllegalArgumentException("Unsafe file name");
        }
    }
}