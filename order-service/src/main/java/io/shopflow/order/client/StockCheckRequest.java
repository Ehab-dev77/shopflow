package io.shopflow.order.client;

import java.util.List;

/** Request body for {@code POST /internal/stock/check}. */
public record StockCheckRequest(List<Line> lines) {

    public record Line(String sku, Integer quantity) {
    }
}
