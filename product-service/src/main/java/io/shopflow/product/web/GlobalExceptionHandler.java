package io.shopflow.product.web;

import io.shopflow.common.error.ApiError;
import io.shopflow.product.domain.InsufficientStockException;
import io.shopflow.product.domain.ProductNotFoundException;
import io.shopflow.product.service.DuplicateSkuException;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.LinkedHashMap;
import java.util.Map;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiError> onValidationError(MethodArgumentNotValidException e,
                                                      HttpServletRequest request) {
        Map<String, String> fieldErrors = new LinkedHashMap<>();
        for (FieldError fieldError : e.getBindingResult().getFieldErrors()) {
            fieldErrors.putIfAbsent(fieldError.getField(), fieldError.getDefaultMessage());
        }
        return ResponseEntity.badRequest().body(ApiError.validation(request.getRequestURI(), fieldErrors));
    }

    @ExceptionHandler(ProductNotFoundException.class)
    public ResponseEntity<ApiError> onNotFound(ProductNotFoundException e, HttpServletRequest request) {
        return status(HttpStatus.NOT_FOUND, "PRODUCT_NOT_FOUND", e.getMessage(), request);
    }

    @ExceptionHandler(DuplicateSkuException.class)
    public ResponseEntity<ApiError> onDuplicateSku(DuplicateSkuException e, HttpServletRequest request) {
        return status(HttpStatus.CONFLICT, "DUPLICATE_SKU", e.getMessage(), request);
    }

    @ExceptionHandler(InsufficientStockException.class)
    public ResponseEntity<ApiError> onInsufficientStock(InsufficientStockException e,
                                                        HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(new ApiError(
                java.time.Instant.now(),
                HttpStatus.CONFLICT.value(),
                "INSUFFICIENT_STOCK",
                e.getMessage(),
                request.getRequestURI(),
                Map.of("sku", e.getSku(),
                        "requested", String.valueOf(e.getRequested()),
                        "available", String.valueOf(e.getAvailable()))));
    }

    @ExceptionHandler(OptimisticLockingFailureException.class)
    public ResponseEntity<ApiError> onConcurrentUpdate(OptimisticLockingFailureException e,
                                                       HttpServletRequest request) {
        // Two writers touched the same product; the caller should re-read and retry.
        return status(HttpStatus.CONFLICT, "CONCURRENT_UPDATE",
                "This product was changed by another request. Please retry.", request);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ApiError> onIllegalArgument(IllegalArgumentException e,
                                                      HttpServletRequest request) {
        return status(HttpStatus.BAD_REQUEST, "INVALID_REQUEST", e.getMessage(), request);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiError> onUnexpectedError(Exception e, HttpServletRequest request) {
        log.error("Unhandled error on {}", request.getRequestURI(), e);
        return status(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_ERROR",
                "Something went wrong. Please try again.", request);
    }

    private ResponseEntity<ApiError> status(HttpStatus status, String code, String message,
                                            HttpServletRequest request) {
        return ResponseEntity.status(status)
                .body(ApiError.of(status.value(), code, message, request.getRequestURI()));
    }
}
