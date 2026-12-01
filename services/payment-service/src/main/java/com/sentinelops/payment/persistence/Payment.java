package com.sentinelops.payment.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "payments")
public class Payment {

    @Id
    private UUID id;

    @Column(name = "order_id", nullable = false)
    private UUID orderId;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false, length = 3)
    private String currency;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private PaymentStatus status;

    @Column(name = "provider_reference", length = 64)
    private String providerReference;

    @Column(name = "idempotency_key", nullable = false, length = 80)
    private String idempotencyKey;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected Payment() {
    }

    public static Payment approved(UUID orderId, BigDecimal amount, String currency, String idempotencyKey) {
        Payment payment = base(orderId, amount, currency, idempotencyKey, PaymentStatus.APPROVED);
        payment.providerReference = "sim-" + payment.id.toString().substring(0, 8);
        return payment;
    }

    public static Payment declined(UUID orderId, BigDecimal amount, String currency, String idempotencyKey) {
        return base(orderId, amount, currency, idempotencyKey, PaymentStatus.DECLINED);
    }

    private static Payment base(
            UUID orderId,
            BigDecimal amount,
            String currency,
            String idempotencyKey,
            PaymentStatus status
    ) {
        Payment payment = new Payment();
        payment.id = UUID.randomUUID();
        payment.orderId = orderId;
        payment.amount = amount;
        payment.currency = currency;
        payment.idempotencyKey = idempotencyKey;
        payment.status = status;
        payment.createdAt = Instant.now();
        return payment;
    }

    public UUID getId() {
        return id;
    }

    public UUID getOrderId() {
        return orderId;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public String getCurrency() {
        return currency;
    }

    public PaymentStatus getStatus() {
        return status;
    }

    public String getProviderReference() {
        return providerReference;
    }
}
