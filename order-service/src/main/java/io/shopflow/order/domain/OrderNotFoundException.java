package io.shopflow.order.domain;

public class OrderNotFoundException extends RuntimeException {

    public OrderNotFoundException(String orderNumber) {
        super("No order found with number " + orderNumber);
    }
}
