package com.sentinelops.webmvc;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("prod")
class LockedApiSecurityTest {

    @Autowired
    private MockMvc mvc;

    @Test
    void businessEndpointsRequireAuthentication() throws Exception {
        mvc.perform(get("/probe")).andExpect(status().isUnauthorized());
    }

    @Test
    void healthStaysPublicForLoadBalancers() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isOk());
    }
}
