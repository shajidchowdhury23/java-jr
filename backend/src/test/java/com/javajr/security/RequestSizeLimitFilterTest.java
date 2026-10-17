package com.javajr.security;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = "javajr.security.max-request-body-bytes=1024")
@AutoConfigureMockMvc
class RequestSizeLimitFilterTest {

    @Autowired
    private MockMvc mvc;

    @Test
    void refusesABodyLargerThanTheLimit() throws Exception {
        String body = "{\"code\":\"" + "a".repeat(2000) + "\"}";

        mvc.perform(post("/api/v1/format").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isPayloadTooLarge())
                .andExpect(jsonPath("$.code").value("REQUEST_TOO_LARGE"));
    }

    @Test
    void acceptsABodyWithinTheLimit() throws Exception {
        mvc.perform(post("/api/v1/format").contentType(MediaType.APPLICATION_JSON).content("{\"code\":\"class A{}\"}"))
                .andExpect(status().isOk());
    }
}