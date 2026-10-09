package com.javajr.sandbox;

public record ExecResult(int exitCode, boolean timedOut, boolean outputLimitExceeded) {
}