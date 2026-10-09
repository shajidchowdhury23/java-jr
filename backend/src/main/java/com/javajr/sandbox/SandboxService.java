package com.javajr.sandbox;

import java.util.Set;

public interface SandboxService {

    Sandbox create(String executionId);

    /** Removes sandboxes that belong to no active execution (left over after a crash). */
    void cleanupOrphans(Set<String> activeExecutionIds);
}