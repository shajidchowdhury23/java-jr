package com.javajr.execution;

import com.javajr.sandbox.Sandbox;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

/** Tracks the sandbox of each running execution so Stop (and shutdown) can kill it. */
@Component
public class ActiveSandboxes {

    private final Map<String, Sandbox> sandboxes = new ConcurrentHashMap<>();

    public void register(String executionId, Sandbox sandbox) {
        sandboxes.put(executionId, sandbox);
    }

    public void unregister(String executionId) {
        sandboxes.remove(executionId);
    }

    /** Returns true if a sandbox existed and was killed. */
    public boolean kill(String executionId) {
        Sandbox sandbox = sandboxes.get(executionId);
        if (sandbox == null) {
            return false;
        }
        sandbox.kill();
        return true;
    }

    public void killAll() {
        List.copyOf(sandboxes.values()).forEach(Sandbox::kill);
    }
}