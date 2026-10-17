package com.javajr.execution;

import java.time.Instant;
import java.util.Iterator;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/** In-memory registry of executions. Finished ones are evicted after the retention period. */
@Component
public class ExecutionStore {

    private final Map<String, ExecutionRecord> records = new ConcurrentHashMap<>();

    public void put(ExecutionRecord record) {
        records.put(record.id(), record);
    }

    public Optional<ExecutionRecord> find(String id) {
        return Optional.ofNullable(records.get(id));
    }

    public void remove(String id) {
        records.remove(id);
    }

    public Set<String> activeIds() {
        return records.values().stream()
                .filter(r -> !r.isTerminal())
                .map(ExecutionRecord::id)
                .collect(Collectors.toSet());
    }



    /** How many unfinished executions belong to this client. */
    public long activeCountFor(String owner) {
        return records.values().stream()
                .filter(record -> record.owner().equals(owner) && !record.isTerminal())
                .count();
    }



    public int evictFinishedBefore(Instant cutoff) {
        int removed = 0;
        for (Iterator<ExecutionRecord> it = records.values().iterator(); it.hasNext(); ) {
            Instant finished = it.next().finishedAt();
            if (finished != null && finished.isBefore(cutoff)) {
                it.remove();
                removed++;
            }
        }
        return removed;
    }
}