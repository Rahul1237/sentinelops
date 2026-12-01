package com.sentinelops.webflux;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.AutoConfigureWebTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.reactive.server.WebTestClient;

@SpringBootTest
@AutoConfigureWebTestClient
@ActiveProfiles("local")
class LocalApiSecurityTest {

    @Autowired
    private WebTestClient client;

    @Test
    void probeEchoesASafeCorrelationId() {
        client.get().uri("/probe")
                .header("X-Correlation-Id", "abc-12345")
                .exchange()
                .expectStatus().isOk()
                .expectHeader().valueEquals("X-Correlation-Id", "abc-12345");
    }

    @Test
    void probeReplacesAnUnsafeCorrelationId() {
        client.get().uri("/probe")
                .header("X-Correlation-Id", "bad id")
                .exchange()
                .expectStatus().isOk()
                .expectHeader().value("X-Correlation-Id", header -> {
                    if ("bad id".equals(header)) {
                        throw new AssertionError("unsafe correlation id was echoed");
                    }
                });
    }
}
