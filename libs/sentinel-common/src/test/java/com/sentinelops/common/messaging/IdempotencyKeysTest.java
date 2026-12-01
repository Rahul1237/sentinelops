package com.sentinelops.common.messaging;

import com.sentinelops.common.api.BadRequestException;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class IdempotencyKeysTest {

    @Test
    void acceptsABoundedToken() {
        assertThat(IdempotencyKeys.require("order-1234")).isEqualTo("order-1234");
    }

    @Test
    void rejectsWhitespaceAndShortValues() {
        assertThatThrownBy(() -> IdempotencyKeys.require("bad key"))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> IdempotencyKeys.require("short"))
                .isInstanceOf(BadRequestException.class);
    }
}
