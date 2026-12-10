package io.shopflow.order.client;

import java.util.List;

/** Request body for {@code POST /internal/stock/reserve} and {@code /release}. */
public record ReserveStockRequest(String orderNumber, List<Line> lines) {

    public record Line(String sku, Integer quantity) {
    }
}
