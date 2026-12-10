package io.shopflow.product.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * @param allAvailable true only when every requested line can be fulfilled
 * @param lines        per-line verdict, including the authoritative price
 */
public record StockCheckResponse(
        boolean allAvailable,
        List<Line> lines
) {

    public record Line(
            String sku,
            String productName,
            int requested,
            int available,
            boolean sufficient,
            BigDecimal unitPrice,
            String currency
    ) {
    }

    public static StockCheckResponse of(List<Line> lines) {
        return new StockCheckResponse(lines.stream().allMatch(Line::sufficient), lines);
    }
}
