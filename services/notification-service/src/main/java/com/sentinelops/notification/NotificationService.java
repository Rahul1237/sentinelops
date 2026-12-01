package com.sentinelops.notification;

import com.sentinelops.common.api.BadRequestException;
import com.sentinelops.notification.persistence.Dispatch;
import com.sentinelops.notification.persistence.DispatchRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
public class NotificationService {

    private static final Set<String> CHANNELS = Set.of("EMAIL");

    private final DispatchRepository dispatches;

    public NotificationService(DispatchRepository dispatches) {
        this.dispatches = dispatches;
    }

    public DispatchOutcome record(UUID orderId, String channel, String idempotencyKey) {
        if (orderId == null) {
            throw new BadRequestException("orderId is required");
        }
        if (!CHANNELS.contains(channel)) {
            throw new BadRequestException("channel must be EMAIL");
        }
        var existing = dispatches.findByIdempotencyKey(idempotencyKey);
        if (existing.isPresent()) {
            return new DispatchOutcome(existing.get(), true);
        }
        try {
            return new DispatchOutcome(dispatches.saveAndFlush(Dispatch.recorded(orderId, channel, idempotencyKey)), false);
        } catch (DataIntegrityViolationException duplicate) {
            Dispatch stored = dispatches.findByIdempotencyKey(idempotencyKey).orElseThrow(() -> duplicate);
            return new DispatchOutcome(stored, true);
        }
    }

    public List<Dispatch> find(UUID orderId) {
        return dispatches.findByOrderIdOrderByCreatedAtAsc(orderId);
    }

    public record DispatchOutcome(Dispatch dispatch, boolean replayed) {
    }
}
