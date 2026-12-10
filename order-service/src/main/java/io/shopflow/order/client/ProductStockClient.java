package io.shopflow.order.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Calls the internal stock endpoints of {@code product-service}. The instance is resolved
 * through Eureka by service name, so no host or port is hard-coded.
 */
@FeignClient(name = "product-service", path = "/internal/stock",
        fallbackFactory = ProductStockClientFallbackFactory.class)
public interface ProductStockClient {

    @PostMapping(value = "/check", consumes = MediaType.APPLICATION_JSON_VALUE)
    StockCheckResponse checkStock(@RequestBody StockCheckRequest request);

    @PostMapping(value = "/reserve", consumes = MediaType.APPLICATION_JSON_VALUE)
    void reserveStock(@RequestBody ReserveStockRequest request);

    @PostMapping(value = "/release", consumes = MediaType.APPLICATION_JSON_VALUE)
    void releaseStock(@RequestBody ReserveStockRequest request);
}
