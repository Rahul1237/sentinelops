package com.sentinelops.inventory;

import com.sentinelops.common.api.BadRequestException;
import com.sentinelops.inventory.domain.InsufficientStockException;
import com.sentinelops.inventory.domain.ReservationNotFoundException;
import com.sentinelops.inventory.persistence.Reservation;
import com.sentinelops.inventory.persistence.ReservationRepository;
import com.sentinelops.inventory.persistence.ReservationStatus;
import com.sentinelops.inventory.persistence.StockItemRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

@Service
public class InventoryService {

    private final StockItemRepository stock;
    private final ReservationRepository reservations;

    public InventoryService(StockItemRepository stock, ReservationRepository reservations) {
        this.stock = stock;
        this.reservations = reservations;
    }

    @Transactional
    public ReservationOutcome reserve(UUID orderId, List<Reservation.Line> requested) {
        var existing = reservations.findByOrderId(orderId);
        if (existing.isPresent()) {
            return new ReservationOutcome(existing.get(), true);
        }
        List<Reservation.Line> lines = normalize(requested);
        for (Reservation.Line line : lines) {
            if (stock.reserve(line.sku(), line.quantity()) != 1) {
                throw new InsufficientStockException(line.sku());
            }
        }
        return new ReservationOutcome(reservations.save(Reservation.hold(orderId, lines)), false);
    }

    @Transactional
    public void release(UUID orderId) {
        Reservation reservation = reservations.findByOrderId(orderId)
                .orElseThrow(() -> new ReservationNotFoundException(orderId));
        if (reservation.getStatus() == ReservationStatus.RELEASED) {
            return;
        }
        for (var line : reservation.getLines()) {
            if (stock.release(line.getSku(), line.getQuantity()) != 1) {
                throw new IllegalStateException("Reserved units are missing for " + line.getSku());
            }
        }
        reservation.release();
    }

    @Transactional(readOnly = true)
    public StockView stock(String sku) {
        return stock.findById(sku)
                .map(item -> new StockView(item.getSku(), item.getAvailable(), item.getReserved()))
                .orElseThrow(() -> new BadRequestException("Unknown sku " + sku));
    }

    private static List<Reservation.Line> normalize(List<Reservation.Line> requested) {
        if (requested == null || requested.isEmpty()) {
            throw new BadRequestException("At least one stock line is required");
        }
        List<Reservation.Line> lines = new ArrayList<>(requested);
        lines.sort(Comparator.comparing(Reservation.Line::sku));
        for (int i = 1; i < lines.size(); i++) {
            if (lines.get(i).sku().equals(lines.get(i - 1).sku())) {
                throw new BadRequestException("Duplicate sku " + lines.get(i).sku());
            }
        }
        return lines;
    }

    public record ReservationOutcome(Reservation reservation, boolean replayed) {
    }

    public record StockView(String sku, int available, int reserved) {
    }
}
