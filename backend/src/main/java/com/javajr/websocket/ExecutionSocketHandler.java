package com.javajr.websocket;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.javajr.exception.ApiException;
import com.javajr.execution.ExecutionRecord;
import com.javajr.execution.ExecutionService;
import java.io.IOException;
import java.net.URI;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import org.springframework.web.util.UriComponentsBuilder;

/** Streams an execution's events to the browser and accepts {"type":"stop"} from it. */
@Component
public class ExecutionSocketHandler extends TextWebSocketHandler {

    private static final Logger log = LoggerFactory.getLogger(ExecutionSocketHandler.class);

    private final ExecutionService executions;
    private final ObjectMapper mapper;
    private final Map<String, SessionPump> pumps = new ConcurrentHashMap<>();

    public ExecutionSocketHandler(ExecutionService executions, ObjectMapper mapper) {
        this.executions = executions;
        this.mapper = mapper;
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws IOException {
        URI uri = session.getUri();
        String executionId = lastPathSegment(uri);

        ExecutionRecord record;
        try {
            record = executions.get(executionId);
        } catch (ApiException e) {
            session.close(CloseStatus.POLICY_VIOLATION.withReason("Unknown execution"));
            return;
        }

        SessionPump pump = new SessionPump(session, record, mapper, afterSeq(uri));
        pumps.put(session.getId(), pump);
        pump.start();
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) {
        SessionPump pump = pumps.get(session.getId());
        if (pump == null) {
            return;
        }
        try {
            JsonNode node = mapper.readTree(message.getPayload());
            if ("stop".equals(node.path("type").asText())) {
                executions.stop(pump.executionId());
            }
        } catch (IOException | ApiException e) {
            log.debug("ignored websocket message: {}", e.getMessage());
        }
    }

    @Override
    public void handleTransportError(WebSocketSession session, Throwable exception) {
        release(session);
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        release(session);
    }

    private void release(WebSocketSession session) {
        SessionPump pump = pumps.remove(session.getId());
        if (pump != null) {
            pump.close();
        }
    }

    private static String lastPathSegment(URI uri) {
        if (uri == null || uri.getPath() == null) {
            return "";
        }
        String path = uri.getPath();
        return path.substring(path.lastIndexOf('/') + 1);
    }

    private static long afterSeq(URI uri) {
        String value = UriComponentsBuilder.fromUri(uri).build().getQueryParams().getFirst("after");
        if (value == null) {
            return 0;
        }
        try {
            return Math.max(0, Long.parseLong(value));
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}