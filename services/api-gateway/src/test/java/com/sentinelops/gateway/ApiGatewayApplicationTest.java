package com.sentinelops.gateway;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.AutoConfigureWebTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cloud.gateway.route.RouteDefinition;
import org.springframework.cloud.gateway.route.RouteDefinitionLocator;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.reactive.server.WebTestClient;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@AutoConfigureWebTestClient
@ActiveProfiles("test")
class ApiGatewayApplicationTest {

    @Autowired
    private WebTestClient client;

    @Autowired
    private RouteDefinitionLocator routes;

    @Test
    void healthIsPublicAndEchoesCorrelation() {
        client.get().uri("/actuator/health")
                .header("X-Correlation-Id", "abc-12345")
                .exchange()
                .expectStatus().isOk()
                .expectHeader().valueEquals("X-Correlation-Id", "abc-12345");
    }

    @Test
    void commerceRoutesAreRegistered() {
        var ids = routes.getRouteDefinitions().map(RouteDefinition::getId).collectList().block();
        assertThat(ids).contains("orders", "payments", "inventory", "notifications");
    }
}
