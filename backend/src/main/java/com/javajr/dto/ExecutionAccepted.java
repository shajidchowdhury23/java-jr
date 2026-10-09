package com.javajr.dto;

import com.javajr.execution.ExecutionStatus;

public record ExecutionAccepted(String executionId, ExecutionStatus status) {
}