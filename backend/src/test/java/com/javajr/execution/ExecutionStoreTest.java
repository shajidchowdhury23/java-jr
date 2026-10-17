package com.javajr.execution;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class ExecutionStoreTest {

    @Test
    void countsOnlyUnfinishedExecutionsOfTheSameOwner() {
        ExecutionStore store = new ExecutionStore();
        ExecutionRecord running1 = new ExecutionRecord("a", ExecutionMode.RUN, "client-1");
        ExecutionRecord running2 = new ExecutionRecord("b", ExecutionMode.RUN, "client-1");
        ExecutionRecord finished = new ExecutionRecord("c", ExecutionMode.RUN, "client-1");
        ExecutionRecord other = new ExecutionRecord("d", ExecutionMode.RUN, "client-2");
        finished.finish(ExecutionStatus.CANCELLED, "stopped", null, "stopped\n");
        for (ExecutionRecord record : new ExecutionRecord[] {running1, running2, finished, other}) {
            store.put(record);
        }

        assertEquals(2, store.activeCountFor("client-1"));
        assertEquals(1, store.activeCountFor("client-2"));
        assertEquals(0, store.activeCountFor("nobody"));
    }
}