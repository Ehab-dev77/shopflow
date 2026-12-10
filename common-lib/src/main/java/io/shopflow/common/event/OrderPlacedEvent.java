package io.shopflow.common.event;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * Published by {@code order-service} to the {@code shopflow.order} exchange once an order has
 * been persisted, and consumed by {@code notification-service}.
 *
 * <p>Events are part of the public contract between services, so fields are only ever added,
 * never removed or repurposed.
 */
public record OrderPlacedEvent(
        String orderNumber,
        Long customerId,
        String customerEmail,
        BigDecimal totalAmount,
        String currency,
        List<Line> lines,
        Instant placedAt
) implements Serializable {

    public static final String EXCHANGE = "shopflow.order";
    public static final String ROUTING_KEY = "order.placed";
    public static final String QUEUE = "shopflow.order.placed.notifications";

    public record Line(String sku, String productName, int quantity, BigDecimal unitPrice)
            implements Serializable {
    }
}
