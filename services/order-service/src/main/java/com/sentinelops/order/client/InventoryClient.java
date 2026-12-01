package com.sentinelops.order.client;

import com.sentinelops.order.domain.OrderLineDraft;

import java.util.List;
import java.util.UUID;

public interface InventoryClient {

    UUID reserve(UUID orderId, List<OrderLineDraft> lines, String idempotencyKey, String correlationId);

    void release(UUID orderId, String correlationId);
}
