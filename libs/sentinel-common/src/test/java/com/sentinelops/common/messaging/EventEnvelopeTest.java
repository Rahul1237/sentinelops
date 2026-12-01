package com.sentinelops.common.messaging;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class EventEnvelopeTest {

    @Test
    void acceptsACompleteEnvelope() {
        EventEnvelope envelope = sample();
        assertThat(envelope.eventType()).isEqualTo(EventTypes.METRIC_OBSERVED);
        assertThat(envelope.schemaVersion()).isEqualTo(1);
    }

    @Test
    void rejectsANonPositiveSchemaVersion() {
        assertThatThrownBy(() -> new EventEnvelope(
                UUID.randomUUID(),
                EventTypes.METRIC_OBSERVED,
                0,
                Instant.now(),
                "order-service",
                null,
                null,
                "{}"
        )).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("schemaVersion");
    }

    @Test
    void correlationHeaderRejectsWhitespaceAndKeepsASafeValue() {
        assertThat(CorrelationIds.resolve("bad id")).isNotEqualTo("bad id");
        assertThat(CorrelationIds.resolve("abc-12345")).isEqualTo("abc-12345");
        assertThat(CorrelationIds.resolve(null)).hasSize(36);
    }

    private static EventEnvelope sample() {
        return new EventEnvelope(
                UUID.randomUUID(),
                EventTypes.METRIC_OBSERVED,
                1,
                Instant.parse("2026-12-01T00:00:00Z"),
                "order-service",
                "trace-1",
                "corr-1234",
                "{\"service\":\"order-service\"}"
        );
    }
}
