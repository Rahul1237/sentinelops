package com.sentinelops.webmvc;

import com.sentinelops.common.api.ApiError;
import com.sentinelops.common.api.BadRequestException;
import org.slf4j.MDC;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.Instant;
import java.util.List;

@RestControllerAdvice
public class ValidationErrorsAdvice {

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ApiError> invalid(MethodArgumentNotValidException exception) {
        List<ApiError.FieldViolation> violations = exception.getBindingResult().getFieldErrors().stream()
                .map(error -> new ApiError.FieldViolation(
                        error.getField(),
                        error.getDefaultMessage() == null ? "invalid" : error.getDefaultMessage()))
                .toList();
        return ResponseEntity.badRequest().body(error("validation_failed", "Request was rejected", violations));
    }

    @ExceptionHandler(BadRequestException.class)
    ResponseEntity<ApiError> badRequest(BadRequestException exception) {
        return ResponseEntity.badRequest().body(error("bad_request", exception.getMessage(), List.of()));
    }

    @ExceptionHandler(MissingRequestHeaderException.class)
    ResponseEntity<ApiError> missingHeader(MissingRequestHeaderException exception) {
        return ResponseEntity.badRequest().body(error(
                "bad_request",
                "Missing required header " + exception.getHeaderName(),
                List.of()));
    }

    private static ApiError error(String code, String message, List<ApiError.FieldViolation> violations) {
        return new ApiError(code, message, MDC.get(CorrelationFilter.MDC_KEY), Instant.now(), violations);
    }
}
