package io.shopflow.product.dto;

import io.shopflow.product.domain.Product;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * Public view of a product. Implements {@link Serializable} because instances are stored in
 * Redis by the cache layer.
 */
public record ProductResponse(
        Long id,
        String sku,
        String name,
        String description,
        BigDecimal price,
        String currency,
        int stockQuantity,
        boolean inStock,
        String category
) implements Serializable {

    public static ProductResponse from(Product product) {
        return new ProductResponse(
                product.getId(),
                product.getSku(),
                product.getName(),
                product.getDescription(),
                product.getPrice(),
                product.getCurrency(),
                product.getStockQuantity(),
                product.getStockQuantity() > 0,
                product.getCategory());
    }
}
