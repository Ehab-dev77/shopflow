package io.shopflow.product.domain;

public class ProductNotFoundException extends RuntimeException {

    public ProductNotFoundException(String sku) {
        super("No product found with SKU " + sku);
    }

    public ProductNotFoundException(Long id) {
        super("No product found with id " + id);
    }
}
