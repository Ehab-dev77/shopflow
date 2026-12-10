package io.shopflow.order.domain;

import java.util.Set;

/** The lifecycle of an order. Illegal transitions are rejected by {@link Order}. */
public enum OrderStatus {

    /** Stock is reserved and the order is awaiting fulfilment. */
    CONFIRMED,

    /** Being prepared for dispatch. */
    PROCESSING,

    /** Handed to the carrier. */
    SHIPPED,

    /** Received by the customer. Terminal. */
    DELIVERED,

    /** Cancelled before dispatch; stock has been returned. Terminal. */
    CANCELLED;

    public Set<OrderStatus> allowedNext() {
        return switch (this) {
            case CONFIRMED -> Set.of(PROCESSING, CANCELLED);
            case PROCESSING -> Set.of(SHIPPED, CANCELLED);
            case SHIPPED -> Set.of(DELIVERED);
            case DELIVERED, CANCELLED -> Set.of();
        };
    }

    public boolean canTransitionTo(OrderStatus next) {
        return allowedNext().contains(next);
    }

    /** @return true once the order can no longer change. */
    public boolean isTerminal() {
        return allowedNext().isEmpty();
    }
}
