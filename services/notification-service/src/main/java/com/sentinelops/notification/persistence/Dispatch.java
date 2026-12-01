package com.sentinelops.notification.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "dispatches")
public class Dispatch {

    @Id
    private UUID id;

    @Column(name = "order_id", nullable = false)
    private UUID orderId;

    @Column(nullable = false, length = 32)
    private String channel;

    @Column(nullable = false, length = 32)
    private String status;

    @Column(name = "idempotency_key", nullable = false, length = 80)
    private String idempotencyKey;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected Dispatch() {
    }

    public static Dispatch recorded(UUID orderId, String channel, String idempotencyKey) {
        Dispatch dispatch = new Dispatch();
        dispatch.id = UUID.randomUUID();
        dispatch.orderId = orderId;
        dispatch.channel = channel;
        dispatch.status = "RECORDED";
        dispatch.idempotencyKey = idempotencyKey;
        dispatch.createdAt = Instant.now();
        return dispatch;
    }

    public UUID getId() {
        return id;
    }

    public UUID getOrderId() {
        return orderId;
    }

    public String getChannel() {
        return channel;
    }

    public String getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
