package io.shopflow.order.domain;

/** Raised when an order is asked to move to a status it cannot reach from where it is. */
public class IllegalOrderTransitionException extends RuntimeException {

    public IllegalOrderTransitionException(OrderStatus from, OrderStatus to) {
        super("An order cannot move from %s to %s".formatted(from, to));
    }
}
