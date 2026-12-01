package com.sentinelops.webmvc;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("local")
class LocalApiSecurityTest {

    @Autowired
    private MockMvc mvc;

    @Test
    void probeEchoesASafeCorrelationId() throws Exception {
        mvc.perform(get("/probe").header("X-Correlation-Id", "abc-12345"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Correlation-Id", "abc-12345"));
    }

    @Test
    void probeReplacesAnUnsafeCorrelationId() throws Exception {
        mvc.perform(get("/probe").header("X-Correlation-Id", "bad id"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Correlation-Id", not("bad id")));
    }
}
