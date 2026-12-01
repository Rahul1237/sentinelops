package com.sentinelops.order.client;

import java.math.BigDecimal;
import java.util.UUID;

public interface PaymentClient {

    UUID charge(UUID orderId, BigDecimal amount, String currency, String idempotencyKey, String correlationId);
}
