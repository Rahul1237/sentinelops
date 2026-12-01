package com.sentinelops.common.messaging;

import com.sentinelops.common.api.BadRequestException;

import java.util.regex.Pattern;

public final class IdempotencyKeys {

    public static final String HEADER = "Idempotency-Key";

    private static final Pattern SAFE = Pattern.compile("[A-Za-z0-9-]{8,80}");

    private IdempotencyKeys() {
    }

    public static String require(String key) {
        if (key == null || !SAFE.matcher(key).matches()) {
            throw new BadRequestException("Idempotency-Key must match [A-Za-z0-9-]{8,80}");
        }
        return key;
    }
}
