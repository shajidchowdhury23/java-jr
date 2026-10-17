package com.javajr.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

/** The explicit empty value also overrides a METRICS_TOKEN set in your shell, so this test is stable. */
@SpringBootTest(properties = "javajr.admin.metrics-token=")
@AutoConfigureMockMvc
class MetricsDisabledTest {

    @Autowired
    private MockMvc mvc;

    @Test
    void theEndpointsDoNotExistWithoutAConfiguredToken() throws Exception {
        mvc.perform(get("/api/v1/metrics").header("X-Admin-Token", "anything"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
        mvc.perform(get("/api/v1/metrics/prometheus"))
                .andExpect(status().isNotFound());
    }
}