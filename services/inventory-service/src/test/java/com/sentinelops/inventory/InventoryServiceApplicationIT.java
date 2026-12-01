package com.sentinelops.inventory;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@Testcontainers
class InventoryServiceApplicationIT {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Container
    static GenericContainer<?> redis = new GenericContainer<>("redis:7-alpine")
            .withCommand("redis-server", "--requirepass", "testpass")
            .withExposedPorts(6379);

    @DynamicPropertySource
    static void redisProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.data.redis.host", redis::getHost);
        registry.add("spring.data.redis.port", () -> redis.getMappedPort(6379));
        registry.add("spring.data.redis.password", () -> "testpass");
    }

    @Autowired
    private TestRestTemplate rest;

    @Test
    void readinessIsUpAndCorrelationIsEchoed() {
        HttpHeaders headers = new HttpHeaders();
        headers.set("X-Correlation-Id", "abc-12345");
        ResponseEntity<String> response = rest.exchange(
                "/actuator/health",
                HttpMethod.GET,
                new HttpEntity<>(headers),
                String.class);

        assertThat(response.getStatusCode().value()).isEqualTo(200);
        assertThat(response.getBody()).contains("UP");
        assertThat(response.getHeaders().getFirst("X-Correlation-Id")).isEqualTo("abc-12345");
    }

    @Test
    void reserveIsIdempotentAndOversellLeavesStockUntouched() {
        UUID orderId = UUID.randomUUID();
        HttpHeaders headers = jsonHeaders("reserve-key-1");
        String body = """
                {"orderId":"%s","lines":[{"sku":"WIDGET-1","quantity":2}]}
                """.formatted(orderId);

        ResponseEntity<String> created = rest.exchange(
                "/api/inventory/reservations", HttpMethod.POST, new HttpEntity<>(body, headers), String.class);
        assertThat(created.getStatusCode().value()).isEqualTo(201);

        ResponseEntity<String> replay = rest.exchange(
                "/api/inventory/reservations", HttpMethod.POST, new HttpEntity<>(body, headers), String.class);
        assertThat(replay.getStatusCode().value()).isEqualTo(200);
        assertThat(stock("WIDGET-1")).contains("\"available\":98");

        HttpHeaders other = jsonHeaders("reserve-key-2");
        String oversell = """
                {"orderId":"%s","lines":[{"sku":"WIDGET-1","quantity":1000}]}
                """.formatted(UUID.randomUUID());
        ResponseEntity<String> rejected = rest.exchange(
                "/api/inventory/reservations", HttpMethod.POST, new HttpEntity<>(oversell, other), String.class);
        assertThat(rejected.getStatusCode().value()).isEqualTo(409);
        assertThat(rejected.getBody()).contains("insufficient_stock");
        assertThat(stock("WIDGET-1")).contains("\"available\":98");

        ResponseEntity<String> released = rest.exchange(
                "/api/inventory/reservations/" + orderId + "/release",
                HttpMethod.POST,
                new HttpEntity<>(headers),
                String.class);
        assertThat(released.getStatusCode().value()).isEqualTo(204);
        assertThat(stock("WIDGET-1")).contains("\"available\":100");
    }

    private String stock(String sku) {
        ResponseEntity<String> response = rest.getForEntity("/api/inventory/stock/" + sku, String.class);
        assertThat(response.getStatusCode().value()).isEqualTo(200);
        return response.getBody();
    }

    private static HttpHeaders jsonHeaders(String idempotencyKey) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("Idempotency-Key", idempotencyKey);
        return headers;
    }
}
