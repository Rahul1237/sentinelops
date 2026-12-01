package com.sentinelops.order;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sentinelops.order.persistence.CustomerOrder;
import com.sentinelops.order.persistence.OrderLine;

import java.util.LinkedHashMap;
import java.util.Map;

final class OrderPlacedPayload {

    private OrderPlacedPayload() {
    }

    static String json(CustomerOrder order, ObjectMapper mapper) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("orderId", order.getId().toString());
        body.put("customerId", order.getCustomerId());
        body.put("currency", order.getCurrency());
        body.put("totalAmount", order.getTotalAmount().toPlainString());
        body.put("lines", order.getLines().stream().map(OrderPlacedPayload::line).toList());
        try {
            return mapper.writeValueAsString(body);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Could not write order.placed.v1 payload", exception);
        }
    }

    private static Map<String, Object> line(OrderLine line) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("sku", line.getSku());
        body.put("quantity", line.getQuantity());
        body.put("unitAmount", line.getUnitAmount().toPlainString());
        return body;
    }
}
