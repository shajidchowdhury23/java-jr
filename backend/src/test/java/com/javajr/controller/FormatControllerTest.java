package com.javajr.controller;

import static org.hamcrest.Matchers.containsString;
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
class FormatControllerTest {

    @Autowired
    private MockMvc mvc;

    private ResultActions format(String json) throws Exception {
        return mvc.perform(post("/api/v1/format").contentType(MediaType.APPLICATION_JSON).content(json));
    }

    @Test
    void formatsValidCode() throws Exception {
        format("{\"code\":\"class A{void f(){int x=1;}}\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.changed").value(true))
                .andExpect(jsonPath("$.formatted").value(containsString("class A {")));
    }

    @Test
    void reportsSyntaxErrorsAs422() throws Exception {
        format("{\"code\":\"class A { void f( }\"}")
                .andExpect(status().is(422))
                .andExpect(jsonPath("$.code").value("FORMAT_SYNTAX_ERROR"));
    }

    @Test
    void rejectsBlankCode() throws Exception {
        format("{\"code\":\"   \"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("EMPTY_SOURCE"));
    }
}