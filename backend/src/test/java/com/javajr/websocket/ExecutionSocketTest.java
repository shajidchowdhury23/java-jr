package com.javajr.websocket;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.javajr.testsupport.SocketCollector;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.web.socket.CloseStatus;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ExecutionSocketTest {

    @LocalServerPort
    private int port;

    @Test
    void unknownExecutionClosesTheSocket() throws Exception {
        SocketCollector collector = new SocketCollector();
        SocketCollector.connect(collector, port, "/ws/executions/doesnotexist", "http://localhost:5173");

        CloseStatus status = collector.closed.get(10, TimeUnit.SECONDS);

        assertEquals(CloseStatus.POLICY_VIOLATION.getCode(), status.getCode());
    }

    @Test
    void foreignOriginIsRejected() {
        SocketCollector collector = new SocketCollector();

        assertThrows(ExecutionException.class, () ->
                SocketCollector.connect(collector, port, "/ws/executions/anything", "http://evil.example"));
    }
}