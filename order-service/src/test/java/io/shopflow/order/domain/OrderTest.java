package io.shopflow.order.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OrderTest {

    private Order newOrder() {
        return Order.place("SF-20261210-ABC123", 1L, "ahmed@example.com",
                "12 Fouad Street, Alexandria", "EGP");
    }

    @Test
    @DisplayName("a new order starts CONFIRMED with a zero total")
    void startsConfirmed() {
        Order order = newOrder();

        assertThat(order.getStatus()).isEqualTo(OrderStatus.CONFIRMED);
        assertThat(order.getTotalAmount()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(order.getItems()).isEmpty();
    }

    @Test
    @DisplayName("the total is the sum of every line, not a value the caller supplies")
    void totalIsDerivedFromLines() {
        Order order = newOrder();

        order.addItem("SKU-1", "Laptop", 2, new BigDecimal("25000.00"));
        order.addItem("SKU-2", "Mouse", 3, new BigDecimal("450.50"));

        assertThat(order.getTotalAmount()).isEqualByComparingTo(new BigDecimal("51351.50"));
        assertThat(order.getItems()).hasSize(2);
    }

    @Test
    @DisplayName("money keeps its exact scale: no floating point drift")
    void totalKeepsExactScale() {
        Order order = newOrder();

        order.addItem("SKU-1", "Item", 3, new BigDecimal("0.10"));

        assertThat(order.getTotalAmount()).isEqualByComparingTo(new BigDecimal("0.30"));
    }

    @Test
    @DisplayName("a line with a non-positive quantity is refused")
    void rejectsNonPositiveQuantity() {
        Order order = newOrder();

        assertThatThrownBy(() -> order.addItem("SKU-1", "Item", 0, BigDecimal.TEN))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("CONFIRMED to PROCESSING to SHIPPED to DELIVERED is the happy path")
    void followsHappyPath() {
        Order order = newOrder();

        order.transitionTo(OrderStatus.PROCESSING);
        order.transitionTo(OrderStatus.SHIPPED);
        order.transitionTo(OrderStatus.DELIVERED);

        assertThat(order.getStatus()).isEqualTo(OrderStatus.DELIVERED);
        assertThat(order.getStatus().isTerminal()).isTrue();
    }

    @Test
    @DisplayName("an order cannot skip straight from CONFIRMED to DELIVERED")
    void rejectsSkippedTransition() {
        Order order = newOrder();

        assertThatThrownBy(() -> order.transitionTo(OrderStatus.DELIVERED))
                .isInstanceOf(IllegalOrderTransitionException.class)
                .hasMessageContaining("CONFIRMED to DELIVERED");
    }

    @Test
    @DisplayName("a shipped order can no longer be cancelled")
    void shippedOrderCannotBeCancelled() {
        Order order = newOrder();
        order.transitionTo(OrderStatus.PROCESSING);
        order.transitionTo(OrderStatus.SHIPPED);

        assertThat(order.isCancellable()).isFalse();
        assertThatThrownBy(() -> order.transitionTo(OrderStatus.CANCELLED))
                .isInstanceOf(IllegalOrderTransitionException.class);
    }

    @Test
    @DisplayName("a cancelled order is terminal and cannot be revived")
    void cancelledOrderIsTerminal() {
        Order order = newOrder();
        order.transitionTo(OrderStatus.CANCELLED);

        assertThat(order.getStatus().isTerminal()).isTrue();
        assertThatThrownBy(() -> order.transitionTo(OrderStatus.PROCESSING))
                .isInstanceOf(IllegalOrderTransitionException.class);
    }

    @Test
    @DisplayName("ownership is checked by customer id")
    void ownershipCheck() {
        Order order = newOrder();

        assertThat(order.belongsTo(1L)).isTrue();
        assertThat(order.belongsTo(99L)).isFalse();
    }
}
