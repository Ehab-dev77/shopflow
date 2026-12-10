package io.shopflow.order.service;

/** Raised when a customer asks for an order that belongs to somebody else. */
public class OrderAccessDeniedException extends RuntimeException {

    public OrderAccessDeniedException(String orderNumber) {
        super("Order " + orderNumber + " does not belong to this account");
    }
}
