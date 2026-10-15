package com.javajr.diagnostics;

/** A crash found in the program's error output, with a beginner-friendly explanation. */
public record RuntimeError(String exceptionType, String message, Integer line, String stackTrace, String explanation) {
}