package io.shopflow.order.service;

/** Raised when the catalogue cannot fulfil one of the requested lines. */
public class OutOfStockException extends RuntimeException {

    private final String sku;
    private final int requested;
    private final int available;

    public OutOfStockException(String sku, int requested, int available) {
        super("Only %d item(s) of %s available, %d requested".formatted(available, sku, requested));
        this.sku = sku;
        this.requested = requested;
        this.available = available;
    }

    public String getSku() {
        return sku;
    }

    public int getRequested() {
        return requested;
    }

    public int getAvailable() {
        return available;
    }
}
