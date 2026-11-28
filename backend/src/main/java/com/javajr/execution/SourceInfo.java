package com.javajr.execution;

/**
 * fileName: where the source is saved. mainClass: what `java` should start (package-qualified).
 * readsInput: the program mentions System.in, so it gets a keyboard and the longer interactive time limit.
 */
public record SourceInfo(String fileName, String mainClass, boolean readsInput) {
}