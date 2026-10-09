package com.javajr.execution;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class ExecutionRecordTest {

    @Test
    void firstTerminalStatusWins() {
        ExecutionRecord record = new ExecutionRecord("abc", ExecutionMode.RUN);
        record.transitionTo(ExecutionStatus.COMPILING);

        assertTrue(record.finish(ExecutionStatus.CANCELLED, "stopped", null, "stopped text\n"));
        assertFalse(record.finish(ExecutionStatus.COMPLETED, "done", 0, "done text\n"));

        assertEquals(ExecutionStatus.CANCELLED, record.getStatus());
        assertTrue(record.toResponse().finished());
        assertEquals("stopped", record.toResponse().message());
    }

    @Test
    void numbersEventsAndAggregatesOutput() {
        ExecutionRecord record = new ExecutionRecord("abc", ExecutionMode.RUN);
        record.append(EventType.STDOUT, "Hello ");
        record.append(EventType.STDOUT, "World");
        record.append(EventType.STDERR, "oops");

        List<ExecutionEvent> events = record.eventsAfter(0);
        assertEquals(3, events.size());
        assertEquals(1, events.get(0).seq());
        assertEquals(3, events.get(2).seq());
        assertEquals("Hello World", record.toResponse().stdout());
        assertEquals("oops", record.toResponse().stderr());
        assertEquals(1, record.eventsAfter(2).size());
    }

    @Test
    void subscriberGetsReplayThenLiveEvents() {
        ExecutionRecord record = new ExecutionRecord("abc", ExecutionMode.RUN);
        record.append(EventType.STDOUT, "one");
        record.append(EventType.STDOUT, "two");

        List<String> received = new ArrayList<>();
        ExecutionRecord.Subscription subscription = record.subscribe(1, e -> received.add(e.text()));
        record.append(EventType.STDOUT, "three");
        subscription.cancel();
        record.append(EventType.STDOUT, "four");

        assertEquals(List.of("two", "three"), received);
    }
}