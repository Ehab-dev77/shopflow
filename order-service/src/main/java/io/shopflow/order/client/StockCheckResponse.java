package io.shopflow.order.client;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

/** Response body of {@code POST /internal/stock/check}. */
public record StockCheckResponse(boolean allAvailable, List<Line> lines) {

    public record Line(
            String sku,
            String productName,
            int requested,
            int available,
            boolean sufficient,
            BigDecimal unitPrice,
            String currency
    ) {

        /** @return true when the SKU does not exist in the catalogue at all. */
        public boolean unknownProduct() {
            return productName == null;
        }
    }

    public Optional<Line> firstUnavailable() {
        return lines.stream().filter(line -> !line.sufficient()).findFirst();
    }

    /** @return the currency every line is priced in, or {@code EGP} when the order is empty. */
    public String currency() {
        return lines.stream()
                .map(Line::currency)
                .filter(c -> c != null && !c.isBlank())
                .findFirst()
                .orElse("EGP");
    }
}
