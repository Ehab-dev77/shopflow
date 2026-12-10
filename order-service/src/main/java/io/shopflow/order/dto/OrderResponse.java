package io.shopflow.order.dto;

import io.shopflow.order.domain.Order;
import io.shopflow.order.domain.OrderItem;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record OrderResponse(
        String orderNumber,
        Long customerId,
        String customerEmail,
        String status,
        BigDecimal totalAmount,
        String currency,
        String shippingAddress,
        List<Line> items,
        boolean cancellable,
        Instant placedAt
) {

    public record Line(String sku, String productName, int quantity,
                       BigDecimal unitPrice, BigDecimal lineTotal) {
    }

    public static OrderResponse from(Order order) {
        return new OrderResponse(
                order.getOrderNumber(),
                order.getCustomerId(),
                order.getCustomerEmail(),
                order.getStatus().name(),
                order.getTotalAmount(),
                order.getCurrency(),
                order.getShippingAddress(),
                order.getItems().stream().map(OrderResponse::line).toList(),
                order.isCancellable(),
                order.getPlacedAt());
    }

    private static Line line(OrderItem item) {
        return new Line(item.getSku(), item.getProductName(), item.getQuantity(),
                item.getUnitPrice(), item.lineTotal());
    }
}
