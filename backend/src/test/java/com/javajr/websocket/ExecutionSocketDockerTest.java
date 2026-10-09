package com.javajr.websocket;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.javajr.execution.ExecutionMode;
import com.javajr.execution.ExecutionRecord;
import com.javajr.execution.ExecutionService;
import com.javajr.execution.ExecutionStatus;
import com.javajr.testsupport.SocketCollector;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "javajr.execution.timeout-ms=5000")
@EnabledIf("com.javajr.testsupport.DockerAvailability#imageReady")
class ExecutionSocketDockerTest {

    private static final String ORIGIN = "http://localhost:5173";

    private static final String HELLO = """
            public class Main {
                public static void main(String[] args) {
                    System.out.println("Hello, Java Jr!");
                }
            }
            """;

    private static final String LOOP = """
            public class Main {
                public static void main(String[] args) {
                    while (true) { }
                }
            }
            """;

    @LocalServerPort
    private int port;

    @Autowired
    private ExecutionService service;

    @Autowired
    private ObjectMapper mapper;

    private List<JsonNode> drain(SocketCollector collector) throws Exception {
        List<JsonNode> events = new ArrayList<>();
        String message;
        while ((message = collector.messages.poll()) != null) {
            events.add(mapper.readTree(message));
        }
        return events;
    }

    @Test
    void streamsEventsInOrderAndClosesWhenFinished() throws Exception {
        ExecutionRecord record = service.submit(HELLO, ExecutionMode.RUN);
        SocketCollector collector = new SocketCollector();
        SocketCollector.connect(collector, port, "/ws/executions/" + record.id(), ORIGIN);

        CloseStatus status = collector.closed.get(45, TimeUnit.SECONDS);
        List<JsonNode> events = drain(collector);

        assertEquals(CloseStatus.NORMAL.getCode(), status.getCode());
        assertEquals(1, events.get(0).get("seq").asLong());

        long previous = 0;
        StringBuilder stdout = new StringBuilder();
        for (JsonNode event : events) {
            long seq = event.get("seq").asLong();
            assertTrue(seq > previous, "events must arrive in order");
            previous = seq;
            if ("STDOUT".equals(event.path("type").asText())) {
                stdout.append(event.get("text").asText());
            }
        }
        assertTrue(stdout.toString().contains("Hello, Java Jr!"));
        assertEquals("COMPLETED", events.get(events.size() - 1).get("status").asText());
    }

    @Test
    void stopMessageCancelsTheRun() throws Exception {
        ExecutionRecord record = service.submit(LOOP, ExecutionMode.RUN);
        SocketCollector collector = new SocketCollector();
        WebSocketSession session = SocketCollector.connect(collector, port, "/ws/executions/" + record.id(), ORIGIN);

        boolean running = false;
        long deadline = System.currentTimeMillis() + 30_000;
        while (!running && System.currentTimeMillis() < deadline) {
            String message = collector.messages.poll(200, TimeUnit.MILLISECONDS);
            if (message != null && "RUNNING".equals(mapper.readTree(message).path("status").asText())) {
                running = true;
            }
        }
        assertTrue(running, "the program never reached RUNNING");

        session.sendMessage(new TextMessage("{\"type\":\"stop\"}"));
        collector.closed.get(30, TimeUnit.SECONDS);

        assertEquals(ExecutionStatus.CANCELLED, record.getStatus());
    }

    @Test
    void afterParameterSkipsEventsAlreadySeen() throws Exception {
        ExecutionRecord record = service.submit(HELLO, ExecutionMode.RUN);
        long deadline = System.currentTimeMillis() + 45_000;
        while (!record.isTerminal() && System.currentTimeMillis() < deadline) {
            Thread.sleep(100);
        }
        assertTrue(record.isTerminal());

        SocketCollector collector = new SocketCollector();
        SocketCollector.connect(collector, port, "/ws/executions/" + record.id() + "?after=2", ORIGIN);
        collector.closed.get(15, TimeUnit.SECONDS);

        List<JsonNode> events = drain(collector);
        assertTrue(!events.isEmpty());
        for (JsonNode event : events) {
            assertTrue(event.get("seq").asLong() > 2);
        }
    }
}