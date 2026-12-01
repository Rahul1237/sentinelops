package com.sentinelops.order.api;

import com.sentinelops.common.api.ApiError;
import com.sentinelops.order.domain.IdempotencyConflictException;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.Instant;
import java.util.List;

@RestControllerAdvice
public class OrderExceptionHandler {

    @ExceptionHandler(IdempotencyConflictException.class)
    ResponseEntity<ApiError> conflict(IdempotencyConflictException exception) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(new ApiError(
                "idempotency_conflict",
                exception.getMessage(),
                MDC.get("correlationId"),
                Instant.now(),
                List.of()));
    }
}
