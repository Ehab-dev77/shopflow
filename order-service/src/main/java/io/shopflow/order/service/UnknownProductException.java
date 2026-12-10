package io.shopflow.order.service;

/** Raised when an order references a SKU that is not in the catalogue. */
public class UnknownProductException extends RuntimeException {

    public UnknownProductException(String sku) {
        super("No product exists with SKU " + sku);
    }
}
