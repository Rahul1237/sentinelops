package com.sentinelops.payment;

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
class PaymentServiceApplicationIT {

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
    void chargeReplayIgnoresALaterDeclineHeader() {
        UUID orderId = UUID.randomUUID();
        String body = """
                {"orderId":"%s","amount":12.50,"currency":"USD"}
                """.formatted(orderId);

        ResponseEntity<String> created = rest.exchange(
                "/api/payments", HttpMethod.POST, new HttpEntity<>(body, paymentHeaders("pay-key-001", false)), String.class);
        assertThat(created.getStatusCode().value()).isEqualTo(201);
        assertThat(created.getBody()).contains("APPROVED");
        assertThat(created.getBody()).contains("sim-");

        ResponseEntity<String> replay = rest.exchange(
                "/api/payments", HttpMethod.POST, new HttpEntity<>(body, paymentHeaders("pay-key-001", true)), String.class);
        assertThat(replay.getStatusCode().value()).isEqualTo(200);
        assertThat(replay.getBody()).contains("APPROVED");
        String paymentId = created.getBody().replaceAll("(?s).*\"paymentId\":\"([^\"]+)\".*", "$1");
        assertThat(paymentId).isNotEqualTo(created.getBody());
        assertThat(replay.getBody()).contains(paymentId);

        ResponseEntity<String> declined = rest.exchange(
                "/api/payments",
                HttpMethod.POST,
                new HttpEntity<>(body.replace(orderId.toString(), UUID.randomUUID().toString()), paymentHeaders("pay-key-002", true)),
                String.class);
        assertThat(declined.getStatusCode().value()).isEqualTo(402);
        assertThat(declined.getBody()).contains("DECLINED");

        ResponseEntity<String> fresh = rest.exchange(
                "/api/payments",
                HttpMethod.POST,
                new HttpEntity<>(body.replace(orderId.toString(), UUID.randomUUID().toString()), paymentHeaders("pay-key-003", false)),
                String.class);
        assertThat(fresh.getStatusCode().value()).isEqualTo(201);
        assertThat(fresh.getBody()).contains("APPROVED");
    }

    private static HttpHeaders paymentHeaders(String key, boolean forceDecline) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("Idempotency-Key", key);
        if (forceDecline) {
            headers.set("X-Force-Decline", "true");
        }
        return headers;
    }
}
