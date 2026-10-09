package com.javajr.execution;

import com.javajr.config.ExecutionProperties;
import com.javajr.sandbox.SandboxService;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Once a minute: drop old finished records and remove containers that belong to no active run. */
@Component
public class ExecutionMaintenance {

    private static final Logger log = LoggerFactory.getLogger(ExecutionMaintenance.class);

    private final ExecutionStore store;
    private final SandboxService sandboxService;
    private final ExecutionProperties props;

    public ExecutionMaintenance(ExecutionStore store, SandboxService sandboxService, ExecutionProperties props) {
        this.store = store;
        this.sandboxService = sandboxService;
        this.props = props;
    }

    @Scheduled(initialDelay = 5000, fixedDelay = 60000)
    void sweep() {
        int evicted = store.evictFinishedBefore(Instant.now().minusSeconds(props.retentionSeconds()));
        if (evicted > 0) {
            log.debug("evicted {} finished executions", evicted);
        }
        try {
            sandboxService.cleanupOrphans(store.activeIds());
        } catch (RuntimeException e) {
            log.debug("sandbox cleanup skipped: {}", e.getMessage());
        }
    }
}