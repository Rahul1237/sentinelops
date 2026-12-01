package com.sentinelops.webflux;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.AutoConfigureWebTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.reactive.server.WebTestClient;

@SpringBootTest
@AutoConfigureWebTestClient
@ActiveProfiles("prod")
class LockedApiSecurityTest {

    @Autowired
    private WebTestClient client;

    @Test
    void businessEndpointsRequireAuthentication() {
        client.get().uri("/probe").exchange().expectStatus().isUnauthorized();
    }

    @Test
    void healthStaysPublicForLoadBalancers() {
        client.get().uri("/actuator/health").exchange().expectStatus().isOk();
    }
}
