package com.sentinelops.order;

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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PlaceOrderServiceTest {

    private final OrderStore store = mock(OrderStore.class);
    private final InventoryClient inventory = mock(InventoryClient.class);
    private final PaymentClient payments = mock(PaymentClient.class);
    private final PlaceOrderService service = new PlaceOrderService(store, inventory, payments);

    private final List<OrderLineDraft> lines = List.of(
            new OrderLineDraft("WIDGET-1", 2, new BigDecimal("5.00")));
    private final String fingerprint = RequestFingerprints.of("cust-1", "USD", lines);

    @BeforeEach
    void noExistingOrder() {
        when(store.findByIdempotencyKey(any())).thenReturn(Optional.empty());
    }

    @Test
    void happyPathReservesThenChargesThenCompletes() {
        CustomerOrder pending = pendingOrder();
        UUID reservationId = UUID.randomUUID();
        UUID paymentId = UUID.randomUUID();
        when(store.insertPending(any(), any(), any(), any(), any(), any(), any())).thenReturn(pending);
        when(inventory.reserve(any(), any(), any(), any())).thenReturn(reservationId);
        when(store.markReserved(pending.getId(), reservationId)).thenAnswer(invocation -> {
            pending.reserve(reservationId);
            return pending;
        });
        when(payments.charge(eq(pending.getId()), eq(new BigDecimal("10.00")), eq("USD"), any(), any()))
                .thenReturn(paymentId);
        when(store.complete(pending.getId(), paymentId, "corr-1234")).thenAnswer(invocation -> {
            pending.complete(paymentId);
            return pending;
        });

        PlaceOrderService.Placement placement = service.place(command());

        assertThat(placement.replayed()).isFalse();
        assertThat(placement.order().getStatus()).isEqualTo(OrderStatus.COMPLETED);
        assertThat(placement.order().getPaymentId()).isEqualTo(paymentId);
        verify(store).complete(pending.getId(), paymentId, "corr-1234");
    }

    @Test
    void stockFailureDoesNotCharge() {
        CustomerOrder pending = pendingOrder();
        when(store.insertPending(any(), any(), any(), any(), any(), any(), any())).thenReturn(pending);
        when(inventory.reserve(any(), any(), any(), any()))
                .thenThrow(new InsufficientStockException("insufficient stock"));
        when(store.markFailed(eq(pending.getId()), eq(FailureCode.INSUFFICIENT_STOCK), anyString()))
                .thenAnswer(invocation -> {
                    pending.fail(FailureCode.INSUFFICIENT_STOCK, invocation.getArgument(2));
                    return pending;
                });

        PlaceOrderService.Placement placement = service.place(command());

        assertThat(placement.order().getStatus()).isEqualTo(OrderStatus.FAILED);
        assertThat(placement.order().getFailureCode()).isEqualTo(FailureCode.INSUFFICIENT_STOCK);
        verify(payments, never()).charge(any(), any(), any(), any(), any());
    }

    @Test
    void dependencyOutageStopsBeforePayment() {
        CustomerOrder pending = pendingOrder();
        when(store.insertPending(any(), any(), any(), any(), any(), any(), any())).thenReturn(pending);
        when(inventory.reserve(any(), any(), any(), any()))
                .thenThrow(new DownstreamUnavailableException("inventory down"));
        when(store.markFailed(eq(pending.getId()), eq(FailureCode.DEPENDENCY_UNAVAILABLE), anyString()))
                .thenAnswer(invocation -> {
                    pending.fail(FailureCode.DEPENDENCY_UNAVAILABLE, invocation.getArgument(2));
                    return pending;
                });

        PlaceOrderService.Placement placement = service.place(command());

        assertThat(placement.order().getFailureCode()).isEqualTo(FailureCode.DEPENDENCY_UNAVAILABLE);
        verify(payments, never()).charge(any(), any(), any(), any(), any());
    }

    @Test
    void declinedPaymentReleasesTheReservation() {
        CustomerOrder pending = pendingOrder();
        UUID reservationId = UUID.randomUUID();
        when(store.insertPending(any(), any(), any(), any(), any(), any(), any())).thenReturn(pending);
        when(inventory.reserve(any(), any(), any(), any())).thenReturn(reservationId);
        when(store.markReserved(pending.getId(), reservationId)).thenAnswer(invocation -> {
            pending.reserve(reservationId);
            return pending;
        });
        when(payments.charge(any(), any(), any(), any(), any()))
                .thenThrow(new PaymentDeclinedException("payment declined"));
        when(store.markCompensated(eq(pending.getId()), anyString())).thenAnswer(invocation -> {
            pending.compensate(invocation.getArgument(1));
            return pending;
        });

        PlaceOrderService.Placement placement = service.place(command());

        assertThat(placement.order().getStatus()).isEqualTo(OrderStatus.COMPENSATED);
        assertThat(placement.order().getFailureCode()).isEqualTo(FailureCode.PAYMENT_DECLINED);
        verify(inventory).release(pending.getId(), "corr-1234");
        verify(store, never()).complete(any(), any(), any());
    }

    @Test
    void releaseFailureAfterDeclineIsRecorded() {
        CustomerOrder pending = pendingOrder();
        UUID reservationId = UUID.randomUUID();
        when(store.insertPending(any(), any(), any(), any(), any(), any(), any())).thenReturn(pending);
        when(inventory.reserve(any(), any(), any(), any())).thenReturn(reservationId);
        when(store.markReserved(pending.getId(), reservationId)).thenAnswer(invocation -> {
            pending.reserve(reservationId);
            return pending;
        });
        when(payments.charge(any(), any(), any(), any(), any()))
                .thenThrow(new PaymentDeclinedException("payment declined"));
        doThrow(new DownstreamUnavailableException("release down")).when(inventory).release(any(), any());
        when(store.markFailed(eq(pending.getId()), eq(FailureCode.RELEASE_FAILED), anyString()))
                .thenAnswer(invocation -> {
                    pending.fail(FailureCode.RELEASE_FAILED, invocation.getArgument(2));
                    return pending;
                });

        PlaceOrderService.Placement placement = service.place(command());

        assertThat(placement.order().getFailureCode()).isEqualTo(FailureCode.RELEASE_FAILED);
        verify(store, never()).markCompensated(any(), any());
    }

    @Test
    void completedReplayDoesNotCallDownstream() {
        CustomerOrder completed = pendingOrder();
        completed.reserve(UUID.randomUUID());
        completed.complete(UUID.randomUUID());
        when(store.findByIdempotencyKey("order-key-1")).thenReturn(Optional.of(completed));

        PlaceOrderService.Placement placement = service.place(command());

        assertThat(placement.replayed()).isTrue();
        assertThat(placement.order().getStatus()).isEqualTo(OrderStatus.COMPLETED);
        verify(store, never()).insertPending(any(), any(), any(), any(), any(), any(), any());
        verify(inventory, never()).reserve(any(), any(), any(), any());
        verify(payments, never()).charge(any(), any(), any(), any(), any());
    }

    @Test
    void reusedKeyWithADifferentBodyConflicts() {
        CustomerOrder stored = pendingOrder();
        stored.reserve(UUID.randomUUID());
        stored.complete(UUID.randomUUID());
        when(store.findByIdempotencyKey("order-key-1")).thenReturn(Optional.of(stored));

        assertThatThrownBy(() -> service.place(new PlaceOrderService.PlaceCommand(
                "cust-1",
                "USD",
                "order-key-1",
                "corr-1234",
                List.of(new OrderLineDraft("WIDGET-2", 1, new BigDecimal("1.00"))))))
                .isInstanceOf(IdempotencyConflictException.class);
    }

    private CustomerOrder pendingOrder() {
        return CustomerOrder.pending(
                UUID.randomUUID(),
                "cust-1",
                "USD",
                "order-key-1",
                fingerprint,
                new BigDecimal("10.00"),
                lines);
    }

    private PlaceOrderService.PlaceCommand command() {
        return new PlaceOrderService.PlaceCommand("cust-1", "USD", "order-key-1", "corr-1234", lines);
    }
}
