package com.javajr.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class ExecutionControllerTest {

    @Autowired
    private MockMvc mvc;

    private org.springframework.test.web.servlet.ResultActions postJson(String path, String json) throws Exception {
        return mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    @Test
    void blankSourceIsRejected() throws Exception {
        postJson("/api/v1/execute", "{\"code\":\"   \"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("EMPTY_SOURCE"));
    }

    @Test
    void missingCodeFieldIsRejected() throws Exception {
        postJson("/api/v1/execute", "{}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.violations[0].field").value("code"));
    }

    @Test
    void oversizedSourceIsRejected() throws Exception {
        postJson("/api/v1/execute", "{\"code\":\"" + "a".repeat(70_000) + "\"}")
                .andExpect(status().isPayloadTooLarge())
                .andExpect(jsonPath("$.code").value("SOURCE_TOO_LARGE"));
    }

    @Test
    void compileEndpointValidatesToo() throws Exception {
        postJson("/api/v1/compile", "{\"code\":\"\"}")
                .andExpect(status().isBadRequest());
    }


    @Test
    void debugEndpointValidatesToo() throws Exception {
        postJson("/api/v1/debug", "{\"code\":\"\"}")
                .andExpect(status().isBadRequest());
    }


    @Test
    void unknownExecutionIsNotFound() throws Exception {
        mvc.perform(get("/api/v1/executions/doesnotexist"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("EXECUTION_NOT_FOUND"));
        mvc.perform(get("/api/v1/executions/doesnotexist/output"))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/v1/stop/doesnotexist"))
                .andExpect(status().isNotFound());
    }

    @Test
    void inputForAnUnknownExecutionIsNotFound() throws Exception {
        postJson("/api/v1/executions/doesnotexist/input", "{\"text\":\"hi\\n\"}")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("EXECUTION_NOT_FOUND"));
    }

    @Test
    void emptyInputIsRejected() throws Exception {
        postJson("/api/v1/executions/doesnotexist/input", "{}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("EMPTY_INPUT"));
    }

    @Test
    void oversizedInputIsRejected() throws Exception {
        postJson("/api/v1/executions/doesnotexist/input", "{\"text\":\"" + "a".repeat(9000) + "\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }
}