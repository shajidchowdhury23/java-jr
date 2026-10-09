package com.javajr.execution;

/** One numbered fact about an execution: a status change or a chunk of text. */
public record ExecutionEvent(long seq, EventType type, String text, ExecutionStatus status) {
}