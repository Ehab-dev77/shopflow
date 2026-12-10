package io.shopflow.common.error;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * The single error shape returned by every ShopFlow service, so that clients can parse failures
 * the same way no matter which service produced them.
 *
 * @param timestamp when the error was produced
 * @param status    HTTP status code
 * @param error     short, machine-friendly error code (e.g. {@code PRODUCT_NOT_FOUND})
 * @param message   human-readable explanation, safe to show to an end user
 * @param path      the request path that failed
 * @param fieldErrors per-field validation messages, empty for non-validation failures
 */
public record ApiError(
        Instant timestamp,
        int status,
        String error,
        String message,
        String path,
        Map<String, String> fieldErrors
) {

    public static ApiError of(int status, String error, String message, String path) {
        return new ApiError(Instant.now(), status, error, message, path, Map.of());
    }

    public static ApiError validation(String path, Map<String, String> fieldErrors) {
        return new ApiError(
                Instant.now(),
                400,
                "VALIDATION_FAILED",
                "One or more fields are invalid",
                path,
                fieldErrors);
    }

    public List<String> messages() {
        return fieldErrors.isEmpty()
                ? List.of(message)
                : fieldErrors.entrySet().stream().map(e -> e.getKey() + ": " + e.getValue()).toList();
    }
}
