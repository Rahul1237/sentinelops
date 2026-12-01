package com.sentinelops.inventory.api;

import com.sentinelops.common.api.ApiError;
import com.sentinelops.inventory.domain.InsufficientStockException;
import com.sentinelops.inventory.domain.ReservationNotFoundException;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.Instant;
import java.util.List;

@RestControllerAdvice
public class InventoryExceptionHandler {

    @ExceptionHandler(InsufficientStockException.class)
    ResponseEntity<ApiError> insufficient(InsufficientStockException exception) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(error("insufficient_stock", exception.getMessage()));
    }

    @ExceptionHandler(ReservationNotFoundException.class)
    ResponseEntity<ApiError> missing(ReservationNotFoundException exception) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(error("reservation_not_found", exception.getMessage()));
    }

    private static ApiError error(String code, String message) {
        return new ApiError(code, message, MDC.get("correlationId"), Instant.now(), List.of());
    }
}
