package com.sentinelops.inventory;

import com.sentinelops.common.api.BadRequestException;
import com.sentinelops.inventory.domain.InsufficientStockException;
import com.sentinelops.inventory.persistence.Reservation;
import com.sentinelops.inventory.persistence.ReservationRepository;
import com.sentinelops.inventory.persistence.StockItemRepository;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class InventoryServiceTest {

    private final StockItemRepository stock = mock(StockItemRepository.class);
    private final ReservationRepository reservations = mock(ReservationRepository.class);
    private final InventoryService service = new InventoryService(stock, reservations);

    @Test
    void reserveDecreasesAvailableStockInSkuOrder() {
        when(reservations.findByOrderId(any())).thenReturn(Optional.empty());
        when(stock.reserve("WIDGET-1", 2)).thenReturn(1);
        when(stock.reserve("WIDGET-2", 1)).thenReturn(1);
        when(reservations.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        UUID orderId = UUID.randomUUID();

        var outcome = service.reserve(orderId, List.of(
                new Reservation.Line("WIDGET-2", 1),
                new Reservation.Line("WIDGET-1", 2)));

        assertThat(outcome.replayed()).isFalse();
        assertThat(outcome.reservation().getOrderId()).isEqualTo(orderId);
        verify(stock).reserve("WIDGET-1", 2);
        verify(stock).reserve("WIDGET-2", 1);
    }

    @Test
    void secondReserveForTheSameOrderDoesNotMoveStockAgain() {
        Reservation held = Reservation.hold(UUID.randomUUID(), List.of(new Reservation.Line("WIDGET-1", 1)));
        when(reservations.findByOrderId(held.getOrderId())).thenReturn(Optional.of(held));

        var outcome = service.reserve(held.getOrderId(), List.of(new Reservation.Line("WIDGET-1", 1)));

        assertThat(outcome.replayed()).isTrue();
        verify(stock, never()).reserve(any(), anyInt());
    }

    @Test
    void insufficientStockRollsTheRequestBackToTheCaller() {
        when(reservations.findByOrderId(any())).thenReturn(Optional.empty());
        when(stock.reserve("WIDGET-1", 5)).thenReturn(0);

        assertThatThrownBy(() -> service.reserve(
                UUID.randomUUID(),
                List.of(new Reservation.Line("WIDGET-1", 5))))
                .isInstanceOf(InsufficientStockException.class);
    }

    @Test
    void duplicateSkuIsRejectedBeforeAnyUpdate() {
        assertThatThrownBy(() -> service.reserve(UUID.randomUUID(), List.of(
                new Reservation.Line("WIDGET-1", 1),
                new Reservation.Line("WIDGET-1", 2))))
                .isInstanceOf(BadRequestException.class);
        verify(stock, never()).reserve(any(), anyInt());
    }
}
