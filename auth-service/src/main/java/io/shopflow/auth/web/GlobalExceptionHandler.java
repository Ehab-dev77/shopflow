package io.shopflow.auth.web;

import io.shopflow.auth.service.AccountDisabledException;
import io.shopflow.auth.service.EmailAlreadyRegisteredException;
import io.shopflow.auth.service.InvalidCredentialsException;
import io.shopflow.common.error.ApiError;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.LinkedHashMap;
import java.util.Map;

/** Turns exceptions into the shared {@link ApiError} shape instead of leaking stack traces. */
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
        return ResponseEntity.badRequest()
                .body(ApiError.validation(request.getRequestURI(), fieldErrors));
    }

    @ExceptionHandler(EmailAlreadyRegisteredException.class)
    public ResponseEntity<ApiError> onDuplicateEmail(EmailAlreadyRegisteredException e,
                                                     HttpServletRequest request) {
        return status(HttpStatus.CONFLICT, "EMAIL_ALREADY_REGISTERED", e.getMessage(), request);
    }

    @ExceptionHandler(InvalidCredentialsException.class)
    public ResponseEntity<ApiError> onBadCredentials(InvalidCredentialsException e,
                                                     HttpServletRequest request) {
        return status(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", e.getMessage(), request);
    }

    @ExceptionHandler(AccountDisabledException.class)
    public ResponseEntity<ApiError> onDisabledAccount(AccountDisabledException e,
                                                      HttpServletRequest request) {
        return status(HttpStatus.FORBIDDEN, "ACCOUNT_DISABLED", e.getMessage(), request);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiError> onUnexpectedError(Exception e, HttpServletRequest request) {
        // Log the detail, return a generic message: internals are not the client's business.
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
