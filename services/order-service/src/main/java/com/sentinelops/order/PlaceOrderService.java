package com.sentinelops.order;

import com.sentinelops.common.api.BadRequestException;
import com.sentinelops.order.client.DownstreamUnavailableException;
import com.sentinelops.order.client.InsufficientStockException;
import com.sentinelops.order.client.InventoryClient;
import com.sentinelops.order.client.PaymentClient;
import com.sentinelops.order.client.PaymentDeclinedException;
import com.sentinelops.order.domain.FailureCode;
import com.sentinelops.order.domain.IdempotencyConflictException;
import com.sentinelops.order.domain.OrderLineDraft;
import com.sentinelops.order.domain.OrderStatus;
import com.sentinelops.order.persistence.CustomerOrder;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

@Service
public class PlaceOrderService {

    private final OrderStore store;
    private final InventoryClient inventory;
    private final PaymentClient payments;

    public PlaceOrderService(OrderStore store, InventoryClient inventory, PaymentClient payments) {
        this.store = store;
        this.inventory = inventory;
        this.payments = payments;
    }

    public Placement place(PlaceCommand command) {
        List<OrderLineDraft> lines = normalize(command.lines());
        BigDecimal total = total(lines);
        String fingerprint = RequestFingerprints.of(command.customerId(), command.currency(), lines);
        var existing = store.findByIdempotencyKey(command.idempotencyKey());
        if (existing.isPresent()) {
            return continueExisting(existing.get(), fingerprint, command.correlationId());
        }
        UUID id = UUID.randomUUID();
        try {
            CustomerOrder created = store.insertPending(
                    id,
                    command.customerId(),
                    command.currency(),
                    command.idempotencyKey(),
                    fingerprint,
                    total,
                    lines);
            return advance(created, command.correlationId());
        } catch (DataIntegrityViolationException duplicate) {
            CustomerOrder raced = store.findByIdempotencyKey(command.idempotencyKey())
                    .orElseThrow(() -> duplicate);
            return continueExisting(raced, fingerprint, command.correlationId());
        }
    }

    private Placement continueExisting(CustomerOrder order, String fingerprint, String correlationId) {
        if (!order.getRequestFingerprint().equals(fingerprint)) {
            throw new IdempotencyConflictException();
        }
        if (order.getStatus().terminal()) {
            return new Placement(order, true);
        }
        return advance(order, correlationId);
    }

    private Placement advance(CustomerOrder order, String correlationId) {
        if (order.getStatus() == OrderStatus.PENDING) {
            try {
                UUID reservationId = inventory.reserve(
                        order.getId(),
                        order.drafts(),
                        order.getId().toString(),
                        correlationId);
                order = store.markReserved(order.getId(), reservationId);
            } catch (InsufficientStockException exception) {
                return new Placement(store.markFailed(order.getId(), FailureCode.INSUFFICIENT_STOCK, exception.getMessage()), false);
            } catch (DownstreamUnavailableException exception) {
                return new Placement(store.markFailed(order.getId(), FailureCode.DEPENDENCY_UNAVAILABLE, exception.getMessage()), false);
            }
        }
        if (order.getStatus() == OrderStatus.RESERVED) {
            try {
                UUID paymentId = payments.charge(
                        order.getId(),
                        order.getTotalAmount(),
                        order.getCurrency(),
                        order.getId().toString(),
                        correlationId);
                return new Placement(store.complete(order.getId(), paymentId, correlationId), false);
            } catch (PaymentDeclinedException exception) {
                try {
                    inventory.release(order.getId(), correlationId);
                    return new Placement(store.markCompensated(order.getId(), exception.getMessage()), false);
                } catch (DownstreamUnavailableException releaseFailure) {
                    return new Placement(
                            store.markFailed(order.getId(), FailureCode.RELEASE_FAILED, releaseFailure.getMessage()),
                            false);
                }
            } catch (DownstreamUnavailableException exception) {
                return new Placement(store.markFailed(order.getId(), FailureCode.DEPENDENCY_UNAVAILABLE, exception.getMessage()), false);
            }
        }
        return new Placement(order, true);
    }

    private static List<OrderLineDraft> normalize(List<OrderLineDraft> requested) {
        if (requested == null || requested.isEmpty() || requested.size() > 20) {
            throw new BadRequestException("An order needs between 1 and 20 lines");
        }
        List<OrderLineDraft> lines = new ArrayList<>();
        for (OrderLineDraft line : requested) {
            if (line.quantity() < 1 || line.quantity() > 1000) {
                throw new BadRequestException("quantity must be between 1 and 1000");
            }
            if (line.unitAmount() == null || line.unitAmount().signum() < 0 || line.unitAmount().scale() > 2) {
                throw new BadRequestException("unitAmount must be non-negative with at most 2 fraction digits");
            }
            lines.add(new OrderLineDraft(line.sku(), line.quantity(), line.unitAmount().setScale(2, RoundingMode.UNNECESSARY)));
        }
        lines.sort(Comparator.comparing(OrderLineDraft::sku));
        for (int i = 1; i < lines.size(); i++) {
            if (lines.get(i).sku().equals(lines.get(i - 1).sku())) {
                throw new BadRequestException("Duplicate sku " + lines.get(i).sku());
            }
        }
        return lines;
    }

    private static BigDecimal total(List<OrderLineDraft> lines) {
        BigDecimal sum = BigDecimal.ZERO;
        for (OrderLineDraft line : lines) {
            sum = sum.add(line.unitAmount().multiply(BigDecimal.valueOf(line.quantity())));
        }
        return sum.setScale(2, RoundingMode.HALF_UP);
    }

    public record PlaceCommand(
            String customerId,
            String currency,
            String idempotencyKey,
            String correlationId,
            List<OrderLineDraft> lines
    ) {
    }

    public record Placement(CustomerOrder order, boolean replayed) {
    }
}
