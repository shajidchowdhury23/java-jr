package com.javajr.dto;

import com.javajr.execution.ExecutionEvent;
import com.javajr.execution.ExecutionStatus;
import java.util.List;

public record ExecutionOutputResponse(
        String executionId,
        ExecutionStatus status,
        boolean finished,
        List<ExecutionEvent> events,
        long lastSeq) {
}