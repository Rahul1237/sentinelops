package com.sentinelops.order.persistence;

import com.sentinelops.order.domain.FailureCode;
import com.sentinelops.order.domain.OrderLineDraft;
import com.sentinelops.order.domain.OrderStatus;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "orders")
public class CustomerOrder {

    @Id
    private UUID id;

    @Column(name = "customer_id", nullable = false, length = 64)
    private String customerId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private OrderStatus status;

    @Column(name = "total_amount", nullable = false, precision = 19, scale = 2)
    private BigDecimal totalAmount;

    @Column(nullable = false, length = 3)
    private String currency;

    @Column(name = "idempotency_key", nullable = false, length = 80)
    private String idempotencyKey;

    @Column(name = "request_fingerprint", nullable = false, length = 64)
    private String requestFingerprint;

    @Column(name = "reservation_id")
    private UUID reservationId;

    @Column(name = "payment_id")
    private UUID paymentId;

    @Enumerated(EnumType.STRING)
    @Column(name = "failure_code", length = 40)
    private FailureCode failureCode;

    @Column(name = "failure_reason", length = 500)
    private String failureReason;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @OneToMany(mappedBy = "customerOrder", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<OrderLine> lines = new ArrayList<>();

    protected CustomerOrder() {
    }

    public static CustomerOrder pending(
            UUID id,
            String customerId,
            String currency,
            String idempotencyKey,
            String requestFingerprint,
            BigDecimal totalAmount,
            List<OrderLineDraft> drafts
    ) {
        CustomerOrder order = new CustomerOrder();
        order.id = id;
        order.customerId = customerId;
        order.currency = currency;
        order.idempotencyKey = idempotencyKey;
        order.requestFingerprint = requestFingerprint;
        order.totalAmount = totalAmount;
        order.status = OrderStatus.PENDING;
        Instant now = Instant.now();
        order.createdAt = now;
        order.updatedAt = now;
        for (OrderLineDraft draft : drafts) {
            order.lines.add(OrderLine.of(order, draft));
        }
        return order;
    }

    public void reserve(UUID reservationId) {
        this.status = OrderStatus.RESERVED;
        this.reservationId = reservationId;
        this.updatedAt = Instant.now();
    }

    public void complete(UUID paymentId) {
        this.status = OrderStatus.COMPLETED;
        this.paymentId = paymentId;
        this.updatedAt = Instant.now();
    }

    public void fail(FailureCode code, String reason) {
        this.status = OrderStatus.FAILED;
        this.failureCode = code;
        this.failureReason = limit(reason);
        this.updatedAt = Instant.now();
    }

    public void compensate(String reason) {
        this.status = OrderStatus.COMPENSATED;
        this.failureCode = FailureCode.PAYMENT_DECLINED;
        this.failureReason = limit(reason);
        this.updatedAt = Instant.now();
    }

    public List<OrderLineDraft> drafts() {
        return lines.stream()
                .map(line -> new OrderLineDraft(line.getSku(), line.getQuantity(), line.getUnitAmount()))
                .toList();
    }

    public UUID getId() {
        return id;
    }

    public String getCustomerId() {
        return customerId;
    }

    public OrderStatus getStatus() {
        return status;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public String getCurrency() {
        return currency;
    }

    public String getRequestFingerprint() {
        return requestFingerprint;
    }

    public UUID getReservationId() {
        return reservationId;
    }

    public UUID getPaymentId() {
        return paymentId;
    }

    public FailureCode getFailureCode() {
        return failureCode;
    }

    public String getFailureReason() {
        return failureReason;
    }

    public List<OrderLine> getLines() {
        return lines;
    }

    private static String limit(String reason) {
        if (reason == null) {
            return null;
        }
        return reason.length() <= 500 ? reason : reason.substring(0, 500);
    }
}
