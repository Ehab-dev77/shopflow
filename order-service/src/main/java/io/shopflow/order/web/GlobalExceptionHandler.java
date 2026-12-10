package io.shopflow.order.web;

import io.shopflow.common.error.ApiError;
import io.shopflow.order.client.ProductServiceUnavailableException;
import io.shopflow.order.domain.IllegalOrderTransitionException;
import io.shopflow.order.domain.OrderNotFoundException;
import io.shopflow.order.service.OrderAccessDeniedException;
import io.shopflow.order.service.OutOfStockException;
import io.shopflow.order.service.UnknownProductException;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.Instant;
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

    @ExceptionHandler(OrderNotFoundException.class)
    public ResponseEntity<ApiError> onOrderNotFound(OrderNotFoundException e,
                                                    HttpServletRequest request) {
        return status(HttpStatus.NOT_FOUND, "ORDER_NOT_FOUND", e.getMessage(), request);
    }

    @ExceptionHandler(UnknownProductException.class)
    public ResponseEntity<ApiError> onUnknownProduct(UnknownProductException e,
                                                     HttpServletRequest request) {
        return status(HttpStatus.BAD_REQUEST, "UNKNOWN_PRODUCT", e.getMessage(), request);
    }

    @ExceptionHandler(OutOfStockException.class)
    public ResponseEntity<ApiError> onOutOfStock(OutOfStockException e, HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(new ApiError(
                Instant.now(),
                HttpStatus.CONFLICT.value(),
                "OUT_OF_STOCK",
                e.getMessage(),
                request.getRequestURI(),
                Map.of("sku", e.getSku(),
                        "requested", String.valueOf(e.getRequested()),
                        "available", String.valueOf(e.getAvailable()))));
    }

    @ExceptionHandler(OrderAccessDeniedException.class)
    public ResponseEntity<ApiError> onAccessDenied(OrderAccessDeniedException e,
                                                   HttpServletRequest request) {
        return status(HttpStatus.FORBIDDEN, "ORDER_ACCESS_DENIED", e.getMessage(), request);
    }

    @ExceptionHandler(IllegalOrderTransitionException.class)
    public ResponseEntity<ApiError> onIllegalTransition(IllegalOrderTransitionException e,
                                                        HttpServletRequest request) {
        return status(HttpStatus.CONFLICT, "ILLEGAL_STATUS_TRANSITION", e.getMessage(), request);
    }

    @ExceptionHandler(ProductServiceUnavailableException.class)
    public ResponseEntity<ApiError> onProductServiceDown(ProductServiceUnavailableException e,
                                                         HttpServletRequest request) {
        // 503 tells the client this is transient and worth retrying, unlike a 500.
        log.warn("Order rejected because product-service was unreachable: {}", e.getMessage());
        return status(HttpStatus.SERVICE_UNAVAILABLE, "CATALOGUE_UNAVAILABLE",
                "The catalogue is temporarily unavailable. Please try again shortly.", request);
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
