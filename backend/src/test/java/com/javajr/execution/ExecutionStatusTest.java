package com.javajr.execution;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ExecutionStatusTest {

    @Test
    void identifiesTerminalStates() {
        assertTrue(ExecutionStatus.COMPLETED.isTerminal());
        assertTrue(ExecutionStatus.CANCELLED.isTerminal());
        assertFalse(ExecutionStatus.RUNNING.isTerminal());
        assertFalse(ExecutionStatus.QUEUED.isTerminal());
    }

    @Test
    void allowsTheNormalPath() {
        assertTrue(ExecutionStatus.QUEUED.canTransitionTo(ExecutionStatus.COMPILING));
        assertTrue(ExecutionStatus.COMPILING.canTransitionTo(ExecutionStatus.COMPILED));
        assertTrue(ExecutionStatus.COMPILED.canTransitionTo(ExecutionStatus.RUNNING));
        assertTrue(ExecutionStatus.RUNNING.canTransitionTo(ExecutionStatus.COMPLETED));
        assertTrue(ExecutionStatus.RUNNING.canTransitionTo(ExecutionStatus.TIMEOUT));
    }

    @Test
    void rejectsSkippingAndBackwardsSteps() {
        assertFalse(ExecutionStatus.QUEUED.canTransitionTo(ExecutionStatus.RUNNING));
        assertFalse(ExecutionStatus.RUNNING.canTransitionTo(ExecutionStatus.COMPILING));
        assertFalse(ExecutionStatus.RUNNING.canTransitionTo(ExecutionStatus.COMPILATION_ERROR));
    }

    @Test
    void terminalStatesNeverChange() {
        for (ExecutionStatus from : ExecutionStatus.values()) {
            if (!from.isTerminal()) {
                continue;
            }
            for (ExecutionStatus to : ExecutionStatus.values()) {
                assertFalse(from.canTransitionTo(to), from + " -> " + to);
            }
        }
    }
}