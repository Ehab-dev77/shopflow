package io.shopflow.order.client;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;

/**
 * Fallback used when the circuit breaker trips or the call fails.
 *
 * <p>There is no safe default for "is this in stock?", so every method fails loudly rather than
 * returning an optimistic answer that would oversell the catalogue. The value of the fallback is
 * a clear 503 to the customer and a log line that names the cause.
 */
@Component
public class ProductStockClientFallbackFactory implements FallbackFactory<ProductStockClient> {

    private static final Logger log = LoggerFactory.getLogger(ProductStockClientFallbackFactory.class);

    @Override
    public ProductStockClient create(Throwable cause) {
        return new ProductStockClient() {

            @Override
            public StockCheckResponse checkStock(StockCheckRequest request) {
                log.warn("Stock check fell back for {} line(s)", request.lines().size(), cause);
                throw new ProductServiceUnavailableException("verify stock availability", cause);
            }

            @Override
            public void reserveStock(ReserveStockRequest request) {
                log.error("Stock reservation fell back for order {}", request.orderNumber(), cause);
                throw new ProductServiceUnavailableException("reserve stock", cause);
            }

            @Override
            public void releaseStock(ReserveStockRequest request) {
                // A failed release leaves stock held; the compensating job retries it.
                log.error("Stock release fell back for order {}; stock stays reserved until retried",
                        request.orderNumber(), cause);
                throw new ProductServiceUnavailableException("release stock", cause);
            }
        };
    }
}
