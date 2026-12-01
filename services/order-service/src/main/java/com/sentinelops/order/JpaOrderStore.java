package com.sentinelops.order;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sentinelops.order.domain.FailureCode;
import com.sentinelops.order.domain.OrderLineDraft;
import com.sentinelops.order.domain.OrderStatus;
import com.sentinelops.order.persistence.CustomerOrder;
import com.sentinelops.order.persistence.CustomerOrderRepository;
import com.sentinelops.order.persistence.OutboxMessage;
import com.sentinelops.order.persistence.OutboxRepository;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class JpaOrderStore implements OrderStore {

    private final CustomerOrderRepository orders;
    private final OutboxRepository outbox;
    private final ObjectMapper mapper;

    public JpaOrderStore(CustomerOrderRepository orders, OutboxRepository outbox, ObjectMapper mapper) {
        this.orders = orders;
        this.outbox = outbox;
        this.mapper = mapper;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<CustomerOrder> findByIdempotencyKey(String idempotencyKey) {
        return orders.findByIdempotencyKey(idempotencyKey);
    }

    @Override
    @Transactional
    public CustomerOrder insertPending(
            UUID id,
            String customerId,
            String currency,
            String idempotencyKey,
            String requestFingerprint,
            BigDecimal totalAmount,
            List<OrderLineDraft> lines
    ) {
        return orders.saveAndFlush(CustomerOrder.pending(
                id, customerId, currency, idempotencyKey, requestFingerprint, totalAmount, lines));
    }

    @Override
    @Transactional
    public CustomerOrder markReserved(UUID orderId, UUID reservationId) {
        CustomerOrder order = locked(orderId);
        if (order.getStatus() == OrderStatus.PENDING) {
            order.reserve(reservationId);
        }
        return order;
    }

    @Override
    @Transactional
    public CustomerOrder complete(UUID orderId, UUID paymentId, String correlationId) {
        CustomerOrder order = locked(orderId);
        if (order.getStatus() == OrderStatus.COMPLETED) {
            return order;
        }
        order.complete(paymentId);
        outbox.save(OutboxMessage.orderPlaced(order, OrderPlacedPayload.json(order, mapper), correlationId));
        return order;
    }

    @Override
    @Transactional
    public CustomerOrder markFailed(UUID orderId, FailureCode code, String reason) {
        CustomerOrder order = locked(orderId);
        if (!order.getStatus().terminal()) {
            order.fail(code, reason);
        }
        return order;
    }

    @Override
    @Transactional
    public CustomerOrder markCompensated(UUID orderId, String reason) {
        CustomerOrder order = locked(orderId);
        if (!order.getStatus().terminal()) {
            order.compensate(reason);
        }
        return order;
    }

    private CustomerOrder locked(UUID orderId) {
        CustomerOrder order = orders.lockById(orderId)
                .orElseThrow(() -> new IllegalStateException("Order " + orderId + " disappeared"));
        order.getLines().size();
        return order;
    }
}
