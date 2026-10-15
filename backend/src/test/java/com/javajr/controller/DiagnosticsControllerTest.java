package com.javajr.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest
@AutoConfigureMockMvc
class DiagnosticsControllerTest {

    @Autowired
    private MockMvc mvc;

    private ResultActions analyze(String json) throws Exception {
        return mvc.perform(post("/api/v1/diagnostics").contentType(MediaType.APPLICATION_JSON).content(json));
    }

    @Test
    void returnsFindingsForParsableCode() throws Exception {
        analyze("{\"code\":\"public class Main { public static void main(String[] a) { int x = 1; } }\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.analyzed").value(true))
                .andExpect(jsonPath("$.diagnostics[0].rule").value("unused-variable"))
                .andExpect(jsonPath("$.diagnostics[0].severity").value("WARNING"))
                .andExpect(jsonPath("$.diagnostics[0].confidence").value("HIGH"));
    }

    @Test
    void skipsAnalysisForSyntaxErrors() throws Exception {
        analyze("{\"code\":\"class A { void f( }\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.analyzed").value(false))
                .andExpect(jsonPath("$.note").isNotEmpty());
    }

    @Test
    void rejectsBlankCode() throws Exception {
        analyze("{\"code\":\"  \"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("EMPTY_SOURCE"));
    }
}