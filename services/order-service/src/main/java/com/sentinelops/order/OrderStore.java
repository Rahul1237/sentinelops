package com.sentinelops.order;

import com.sentinelops.order.domain.FailureCode;
import com.sentinelops.order.domain.OrderLineDraft;
import com.sentinelops.order.persistence.CustomerOrder;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface OrderStore {

    Optional<CustomerOrder> findByIdempotencyKey(String idempotencyKey);

    CustomerOrder insertPending(
            UUID id,
            String customerId,
            String currency,
            String idempotencyKey,
            String requestFingerprint,
            BigDecimal totalAmount,
            List<OrderLineDraft> lines
    );

    CustomerOrder markReserved(UUID orderId, UUID reservationId);

    CustomerOrder complete(UUID orderId, UUID paymentId, String correlationId);

    CustomerOrder markFailed(UUID orderId, FailureCode code, String reason);

    CustomerOrder markCompensated(UUID orderId, String reason);
}
