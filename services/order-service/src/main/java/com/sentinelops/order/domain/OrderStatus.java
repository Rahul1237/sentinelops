package com.sentinelops.order.domain;

public enum OrderStatus {
    PENDING,
    RESERVED,
    COMPLETED,
    COMPENSATED,
    FAILED;

    public boolean terminal() {
        return this == COMPLETED || this == COMPENSATED || this == FAILED;
    }
}
