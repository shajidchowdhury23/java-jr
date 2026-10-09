package com.javajr.websocket;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.javajr.execution.ExecutionEvent;
import com.javajr.execution.ExecutionRecord;
import java.io.IOException;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

/**
 * Sends one execution's events to one WebSocket session.
 * The record calls enqueue() while holding its lock, so enqueue() never blocks;
 * a dedicated virtual thread does the (possibly slow) network writes.
 */
final class SessionPump {

    private static final Logger log = LoggerFactory.getLogger(SessionPump.class);
    private static final int QUEUE_CAPACITY = 10_000;

    private final WebSocketSession session;
    private final ObjectMapper mapper;
    private final String executionId;
    private final BlockingQueue<ExecutionEvent> queue = new LinkedBlockingQueue<>(QUEUE_CAPACITY);
    private final ExecutionRecord.Subscription subscription;
    private final Thread thread;
    private volatile boolean closed;
    private volatile boolean overflowed;

    SessionPump(WebSocketSession session, ExecutionRecord record, ObjectMapper mapper, long afterSeq) {
        this.session = session;
        this.mapper = mapper;
        this.executionId = record.id();
        this.thread = Thread.ofVirtual().name("ws-" + session.getId()).unstarted(this::drain);
        this.subscription = record.subscribe(afterSeq, this::enqueue);
    }

    String executionId() {
        return executionId;
    }

    void start() {
        thread.start();
    }

    void close() {
        closed = true;
        subscription.cancel();
    }

    private void enqueue(ExecutionEvent event) {
        if (!queue.offer(event)) {
            overflowed = true;
        }
    }

    private void drain() {
        try {
            while (!closed) {
                ExecutionEvent event = queue.poll(100, TimeUnit.MILLISECONDS);
                if (overflowed) {
                    closeSession(CloseStatus.SERVICE_OVERLOAD.withReason("Too slow; reconnect with ?after=<lastSeq>"));
                    return;
                }
                if (event == null) {
                    continue;
                }
                session.sendMessage(new TextMessage(mapper.writeValueAsString(event)));
                if (event.status() != null && event.status().isTerminal()) {
                    closeSession(CloseStatus.NORMAL);
                    return;
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (IOException | RuntimeException e) {
            log.debug("websocket send failed session={}: {}", session.getId(), e.getMessage());
            closeSession(CloseStatus.SERVER_ERROR);
        } finally {
            subscription.cancel();
        }
    }

    private void closeSession(CloseStatus status) {
        try {
            session.close(status);
        } catch (IOException ignored) {
            // The client is already gone.
        }
    }
}