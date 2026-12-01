package com.sentinelops.order.api;

import com.sentinelops.common.messaging.CorrelationIds;
import com.sentinelops.common.messaging.IdempotencyKeys;
import com.sentinelops.order.PlaceOrderService;
import com.sentinelops.order.domain.FailureCode;
import com.sentinelops.order.domain.OrderLineDraft;
import com.sentinelops.order.domain.OrderStatus;
import com.sentinelops.order.persistence.CustomerOrder;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.slf4j.MDC;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final PlaceOrderService orders;

    public OrderController(PlaceOrderService orders) {
        this.orders = orders;
    }

    @PostMapping
    public ResponseEntity<OrderResponse> place(
            @RequestHeader(IdempotencyKeys.HEADER) String idempotencyKey,
            @Valid @RequestBody PlaceOrderRequest request
    ) {
        String correlationId = MDC.get("correlationId");
        PlaceOrderService.Placement placement = orders.place(new PlaceOrderService.PlaceCommand(
                request.customerId(),
                request.currency(),
                IdempotencyKeys.require(idempotencyKey),
                correlationId == null ? CorrelationIds.resolve(null) : correlationId,
                request.lines().stream()
                        .map(line -> new OrderLineDraft(line.sku(), line.quantity(), line.unitAmount()))
                        .toList()));
        CustomerOrder order = placement.order();
        return ResponseEntity.status(placement.replayed() ? 200 : status(order)).body(OrderResponse.from(order, placement.replayed()));
    }

    private static int status(CustomerOrder order) {
        return switch (order.getStatus()) {
            case COMPLETED -> 201;
            case COMPENSATED -> 402;
            case FAILED -> failureStatus(order.getFailureCode());
            case PENDING, RESERVED -> 500;
        };
    }

    private static int failureStatus(FailureCode code) {
        if (code == FailureCode.INSUFFICIENT_STOCK) {
            return 409;
        }
        return 503;
    }

    public record PlaceOrderRequest(
            @NotBlank @Size(max = 64) String customerId,
            @NotBlank @Pattern(regexp = "[A-Z]{3}") String currency,
            @NotEmpty @Size(max = 20) List<@Valid LineRequest> lines
    ) {
    }

    public record LineRequest(
            @NotBlank @Size(max = 64) String sku,
            @Positive int quantity,
            @NotNull BigDecimal unitAmount
    ) {
    }

    public record OrderResponse(
            UUID id,
            String customerId,
            OrderStatus status,
            BigDecimal totalAmount,
            String currency,
            UUID reservationId,
            UUID paymentId,
            String failureCode,
            String failureReason,
            List<LineResponse> lines,
            boolean replayed
    ) {
        static OrderResponse from(CustomerOrder order, boolean replayed) {
            return new OrderResponse(
                    order.getId(),
                    order.getCustomerId(),
                    order.getStatus(),
                    order.getTotalAmount(),
                    order.getCurrency(),
                    order.getReservationId(),
                    order.getPaymentId(),
                    order.getFailureCode() == null ? null : order.getFailureCode().name(),
                    order.getFailureReason(),
                    order.drafts().stream()
                            .map(line -> new LineResponse(line.sku(), line.quantity(), line.unitAmount()))
                            .toList(),
                    replayed);
        }
    }

    public record LineResponse(String sku, int quantity, BigDecimal unitAmount) {
    }
}
