package com.javajr.sandbox;

public record CommandResult(int exitCode, String stdout, String stderr, boolean timedOut) {
}