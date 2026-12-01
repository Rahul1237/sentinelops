package com.sentinelops.common.messaging;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Versioned event wrapper. The payload stays a JSON string so this jar does not
 * bind services to one JSON library. Consumers validate the payload against the
 * schema for {@code eventType}.
 */
public record EventEnvelope(
        UUID eventId,
        String eventType,
        int schemaVersion,
        Instant occurredAt,
        String producer,
        String traceId,
        String correlationId,
        String payloadJson
) {
    public EventEnvelope {
        Objects.requireNonNull(eventId, "eventId");
        Objects.requireNonNull(eventType, "eventType");
        if (eventType.isBlank()) {
            throw new IllegalArgumentException("eventType must not be blank");
        }
        if (schemaVersion < 1) {
            throw new IllegalArgumentException("schemaVersion must be >= 1");
        }
        Objects.requireNonNull(occurredAt, "occurredAt");
        Objects.requireNonNull(producer, "producer");
        if (producer.isBlank()) {
            throw new IllegalArgumentException("producer must not be blank");
        }
        Objects.requireNonNull(payloadJson, "payloadJson");
        if (payloadJson.isBlank()) {
            throw new IllegalArgumentException("payloadJson must not be blank");
        }
    }
}
