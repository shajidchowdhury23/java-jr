package com.javajr.execution;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * The execution state machine. Non-terminal states have outgoing transitions;
 * terminal states have none, so a finished run can never change again.
 */
public enum ExecutionStatus {
    QUEUED,
    COMPILING,
    COMPILED,
    RUNNING,
    COMPLETED,
    COMPILATION_ERROR,
    RUNTIME_ERROR,
    TIMEOUT,
    MEMORY_LIMIT,
    OUTPUT_LIMIT,
    CANCELLED,
    SANDBOX_ERROR,
    SYSTEM_ERROR;

    private static final Map<ExecutionStatus, Set<ExecutionStatus>> NEXT = new EnumMap<>(ExecutionStatus.class);

    static {
        Set<ExecutionStatus> failures = EnumSet.of(CANCELLED, SANDBOX_ERROR, SYSTEM_ERROR);
        NEXT.put(QUEUED, with(failures, COMPILING));
        NEXT.put(COMPILING, with(failures, COMPILED, COMPILATION_ERROR, TIMEOUT));
        NEXT.put(COMPILED, with(failures, RUNNING, COMPLETED));
        NEXT.put(RUNNING, with(failures, COMPLETED, RUNTIME_ERROR, TIMEOUT, MEMORY_LIMIT, OUTPUT_LIMIT));
    }

    private static Set<ExecutionStatus> with(Set<ExecutionStatus> base, ExecutionStatus... more) {
        Set<ExecutionStatus> set = EnumSet.copyOf(base);
        set.addAll(Set.of(more));
        return set;
    }

    public boolean isTerminal() {
        return !NEXT.containsKey(this);
    }

    public boolean canTransitionTo(ExecutionStatus next) {
        return NEXT.getOrDefault(this, Set.of()).contains(next);
    }
}