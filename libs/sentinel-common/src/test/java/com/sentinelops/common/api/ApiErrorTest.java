package com.sentinelops.common.api;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ApiErrorTest {

    @Test
    void copiesViolationsSoCallersCannotMutateTheError() {
        List<ApiError.FieldViolation> violations = new ArrayList<>();
        violations.add(new ApiError.FieldViolation("sku", "required"));
        ApiError error = new ApiError(
                "validation_failed",
                "Request was rejected",
                "abc-12345",
                Instant.parse("2026-12-01T00:00:00Z"),
                violations
        );

        violations.clear();

        assertThat(error.violations()).hasSize(1);
        assertThat(error.violations().getFirst().field()).isEqualTo("sku");
    }
}
