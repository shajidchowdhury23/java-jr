package com.javajr.controller;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest(properties = "javajr.admin.metrics-token=secret-token")
@AutoConfigureMockMvc
class MetricsControllerTest {

    @Autowired
    private MockMvc mvc;

    private ResultActions call(String path, String token, String client) throws Exception {
        var request = get(path).with(r -> {
            r.setRemoteAddr(client);
            return r;
        });
        if (token != null) {
            request = request.header("X-Admin-Token", token);
        }
        return mvc.perform(request);
    }

    @Test
    void refusesARequestWithoutAToken() throws Exception {
        call("/api/v1/metrics", null, "10.2.0.1")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void refusesAWrongToken() throws Exception {
        call("/api/v1/metrics", "not-the-token", "10.2.0.2")
                .andExpect(status().isUnauthorized());
        call("/api/v1/metrics/prometheus", "not-the-token", "10.2.0.2")
                .andExpect(status().isUnauthorized());
    }

    @Test
    void returnsTheSummaryForTheRightToken() throws Exception {
        call("/api/v1/metrics", "secret-token", "10.2.0.3")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.executions.total").isNumber())
                .andExpect(jsonPath("$.now.active").isNumber())
                .andExpect(jsonPath("$.timings.run.count").isNumber())
                .andExpect(jsonPath("$.timings.sandboxStart.count").isNumber());
    }

    @Test
    void servesPrometheusTextForTheRightToken() throws Exception {
        call("/api/v1/metrics/prometheus", "secret-token", "10.2.0.4")
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("javajr_executions_active")))
                .andExpect(content().string(containsString("jvm_memory_used_bytes")));
    }

    @Test
    void locksOutRepeatedWrongGuessesButNotTheRightToken() throws Exception {
        for (int i = 0; i < 5; i++) {
            call("/api/v1/metrics", "guess-" + i, "10.2.0.5").andExpect(status().isUnauthorized());
        }
        call("/api/v1/metrics", "guess-6", "10.2.0.5")
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("RATE_LIMITED"));

        call("/api/v1/metrics", "secret-token", "10.2.0.5").andExpect(status().isOk());
    }
}