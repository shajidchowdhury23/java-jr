package com.javajr.security;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * With 4 running requests per minute the bucket holds a burst of 3 and refills very slowly.
 * Every test uses its own caller address, so the tests never affect each other.
 */
@SpringBootTest(properties = "javajr.security.rate-limit-executions-per-minute=4")
@AutoConfigureMockMvc
class RateLimitFilterTest {

    @Autowired
    private MockMvc mvc;

    /** Sends a blank program, which validation rejects with 400, but which still counts against the limit. */
    private ResultActions send(String path, String client) throws Exception {
        return mvc.perform(post(path)
                .with(request -> {
                    request.setRemoteAddr(client);
                    return request;
                })
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"code\":\"\"}"));
    }

    /** Uses up the whole burst of one caller. */
    private void exhaust(String client) throws Exception {
        for (int i = 0; i < 3; i++) {
            send("/api/v1/execute", client).andExpect(status().isBadRequest());
        }
    }

    @Test
    void blocksABurstWithAClearMessage() throws Exception {
        String client = "10.1.0.1";
        exhaust(client);

        String retryAfter = send("/api/v1/execute", client)
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"))
                .andExpect(jsonPath("$.code").value("RATE_LIMITED"))
                .andExpect(jsonPath("$.message").isNotEmpty())
                .andReturn().getResponse().getHeader("Retry-After");

        assertTrue(Integer.parseInt(retryAfter) > 0, "Retry-After should be a positive number of seconds");
    }

    @Test
    void runDebugAndCompileShareOneBucket() throws Exception {
        String client = "10.1.0.2";

        send("/api/v1/execute", client).andExpect(status().isBadRequest());
        send("/api/v1/debug", client).andExpect(status().isBadRequest());
        send("/api/v1/compile", client).andExpect(status().isBadRequest());

        send("/api/v1/execute", client).andExpect(status().isTooManyRequests());
        send("/api/v1/debug", client).andExpect(status().isTooManyRequests());
        send("/api/v1/compile", client).andExpect(status().isTooManyRequests());
    }

    @Test
    void formattingAndAnalysisHaveTheirOwnLooserBucket() throws Exception {
        String client = "10.1.0.3";
        exhaust(client);
        send("/api/v1/execute", client).andExpect(status().isTooManyRequests());

        send("/api/v1/format", client).andExpect(status().isBadRequest());
        send("/api/v1/diagnostics", client).andExpect(status().isBadRequest());
    }

    @Test
    void callersDoNotAffectEachOther() throws Exception {
        exhaust("10.1.0.4");
        send("/api/v1/execute", "10.1.0.4").andExpect(status().isTooManyRequests());

        send("/api/v1/execute", "10.1.0.5").andExpect(status().isBadRequest());
    }
}