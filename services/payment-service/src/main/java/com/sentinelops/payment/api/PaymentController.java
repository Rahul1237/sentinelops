package com.sentinelops.payment.api;

import com.sentinelops.common.messaging.IdempotencyKeys;
import com.sentinelops.payment.PaymentService;
import com.sentinelops.payment.persistence.Payment;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.UUID;

@RestController
@RequestMapping("/api/payments")
public class PaymentController {

    static final String FORCE_DECLINE = "X-Force-Decline";

    private final PaymentService payments;

    public PaymentController(PaymentService payments) {
        this.payments = payments;
    }

    @PostMapping
    public ResponseEntity<PaymentResponse> charge(
            @RequestHeader(IdempotencyKeys.HEADER) String idempotencyKey,
            @RequestHeader(value = FORCE_DECLINE, required = false) String forceDecline,
            @Valid @RequestBody ChargeRequest request
    ) {
        String key = IdempotencyKeys.require(idempotencyKey);
        var outcome = payments.charge(
                request.orderId(),
                request.amount(),
                request.currency(),
                key,
                "true".equals(forceDecline));
        Payment payment = outcome.payment();
        PaymentResponse body = new PaymentResponse(
                payment.getId(),
                payment.getOrderId(),
                payment.getAmount(),
                payment.getCurrency(),
                payment.getStatus().name(),
                payment.getProviderReference());
        int status;
        if (outcome.replayed()) {
            status = 200;
        } else if (payment.getStatus() == com.sentinelops.payment.persistence.PaymentStatus.DECLINED) {
            status = 402;
        } else {
            status = 201;
        }
        return ResponseEntity.status(status).body(body);
    }

    public record ChargeRequest(
            @NotNull UUID orderId,
            @NotNull @Positive BigDecimal amount,
            @NotNull @Size(min = 3, max = 3) String currency
    ) {
    }

    public record PaymentResponse(
            UUID paymentId,
            UUID orderId,
            BigDecimal amount,
            String currency,
            String status,
            String providerReference
    ) {
    }
}
