package com.sentinelops.payment;

import com.sentinelops.common.api.BadRequestException;
import com.sentinelops.payment.persistence.Payment;
import com.sentinelops.payment.persistence.PaymentRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.UUID;

@Service
public class PaymentService {

    private final PaymentRepository payments;

    public PaymentService(PaymentRepository payments) {
        this.payments = payments;
    }

    public PaymentOutcome charge(UUID orderId, BigDecimal amount, String currency, String idempotencyKey, boolean forceDecline) {
        if (amount == null || amount.signum() <= 0) {
            throw new BadRequestException("amount must be positive");
        }
        if (currency == null || !currency.matches("[A-Z]{3}")) {
            throw new BadRequestException("currency must be a three-letter ISO code");
        }
        var existing = payments.findByIdempotencyKey(idempotencyKey);
        if (existing.isPresent()) {
            return new PaymentOutcome(existing.get(), true);
        }
        Payment payment = forceDecline
                ? Payment.declined(orderId, amount, currency, idempotencyKey)
                : Payment.approved(orderId, amount, currency, idempotencyKey);
        try {
            return new PaymentOutcome(payments.saveAndFlush(payment), false);
        } catch (DataIntegrityViolationException duplicate) {
            Payment stored = payments.findByIdempotencyKey(idempotencyKey).orElseThrow(() -> duplicate);
            return new PaymentOutcome(stored, true);
        }
    }

    public record PaymentOutcome(Payment payment, boolean replayed) {
    }
}
