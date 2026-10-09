package com.javajr.execution;

/** fileName: where the source is saved. mainClass: what `java` should start (package-qualified). */
public record SourceInfo(String fileName, String mainClass) {
}