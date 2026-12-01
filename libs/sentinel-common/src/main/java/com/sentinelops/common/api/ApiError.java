package com.sentinelops.common.api;

import java.time.Instant;
import java.util.List;
import java.util.Objects;

public record ApiError(
        String code,
        String message,
        String correlationId,
        Instant timestamp,
        List<FieldViolation> violations
) {
    public ApiError {
        Objects.requireNonNull(code, "code");
        Objects.requireNonNull(message, "message");
        Objects.requireNonNull(timestamp, "timestamp");
        violations = violations == null ? List.of() : List.copyOf(violations);
    }

    public record FieldViolation(String field, String message) {
        public FieldViolation {
            Objects.requireNonNull(field, "field");
            Objects.requireNonNull(message, "message");
        }
    }
}
