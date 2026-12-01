package com.sentinelops.inventory.api;

import com.sentinelops.common.messaging.IdempotencyKeys;
import com.sentinelops.inventory.InventoryService;
import com.sentinelops.inventory.persistence.Reservation;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/inventory")
public class InventoryController {

    private final InventoryService inventory;

    public InventoryController(InventoryService inventory) {
        this.inventory = inventory;
    }

    @PostMapping("/reservations")
    public ResponseEntity<ReservationResponse> reserve(
            @RequestHeader(IdempotencyKeys.HEADER) String idempotencyKey,
            @Valid @RequestBody ReserveRequest request
    ) {
        IdempotencyKeys.require(idempotencyKey);
        var outcome = inventory.reserve(request.orderId(), request.toLines());
        Reservation reservation = outcome.reservation();
        var body = new ReservationResponse(
                reservation.getId(),
                reservation.getOrderId(),
                reservation.getStatus().name(),
                reservation.getLines().stream()
                        .map(line -> new ReservedLine(line.getSku(), line.getQuantity()))
                        .toList());
        return ResponseEntity.status(outcome.replayed() ? 200 : 201).body(body);
    }

    @PostMapping("/reservations/{orderId}/release")
    public ResponseEntity<Void> release(@PathVariable UUID orderId) {
        inventory.release(orderId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/stock/{sku}")
    public InventoryService.StockView stock(@PathVariable String sku) {
        return inventory.stock(sku);
    }

    public record ReserveRequest(
            UUID orderId,
            @NotEmpty @Size(max = 20) List<@Valid LineRequest> lines
    ) {
        List<Reservation.Line> toLines() {
            if (orderId == null) {
                throw new com.sentinelops.common.api.BadRequestException("orderId is required");
            }
            return lines.stream().map(line -> new Reservation.Line(line.sku(), line.quantity())).toList();
        }
    }

    public record LineRequest(
            @NotBlank @Size(max = 64) String sku,
            @Positive int quantity
    ) {
    }

    public record ReservationResponse(
            UUID reservationId,
            UUID orderId,
            String status,
            List<ReservedLine> lines
    ) {
    }

    public record ReservedLine(String sku, int quantity) {
    }
}
