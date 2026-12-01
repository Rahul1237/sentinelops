package com.sentinelops.notification.api;

import com.sentinelops.common.messaging.IdempotencyKeys;
import com.sentinelops.notification.NotificationService;
import com.sentinelops.notification.persistence.Dispatch;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    private final NotificationService notifications;

    public NotificationController(NotificationService notifications) {
        this.notifications = notifications;
    }

    @PostMapping("/dispatches")
    public ResponseEntity<DispatchResponse> record(
            @RequestHeader(IdempotencyKeys.HEADER) String idempotencyKey,
            @Valid @RequestBody DispatchRequest request
    ) {
        var outcome = notifications.record(request.orderId(), request.channel(), IdempotencyKeys.require(idempotencyKey));
        return ResponseEntity.status(outcome.replayed() ? 200 : 201).body(DispatchResponse.from(outcome.dispatch()));
    }

    @GetMapping("/dispatches")
    public List<DispatchResponse> list(@RequestParam UUID orderId) {
        return notifications.find(orderId).stream().map(DispatchResponse::from).toList();
    }

    public record DispatchRequest(@NotNull UUID orderId, @NotBlank String channel) {
    }

    public record DispatchResponse(UUID id, UUID orderId, String channel, String status, Instant createdAt) {
        static DispatchResponse from(Dispatch dispatch) {
            return new DispatchResponse(
                    dispatch.getId(),
                    dispatch.getOrderId(),
                    dispatch.getChannel(),
                    dispatch.getStatus(),
                    dispatch.getCreatedAt());
        }
    }
}
