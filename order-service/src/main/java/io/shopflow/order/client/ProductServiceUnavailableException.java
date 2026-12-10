package io.shopflow.order.client;

/**
 * Raised when {@code product-service} cannot be reached or the circuit breaker is open.
 * An order is never accepted on guesswork: without a stock answer the request fails.
 */
public class ProductServiceUnavailableException extends RuntimeException {

    public ProductServiceUnavailableException(String operation, Throwable cause) {
        super("product-service is unavailable, could not " + operation, cause);
    }
}
