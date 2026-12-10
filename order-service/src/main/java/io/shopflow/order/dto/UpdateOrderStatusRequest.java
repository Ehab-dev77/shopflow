package io.shopflow.order.dto;

import io.shopflow.order.domain.OrderStatus;
import jakarta.validation.constraints.NotNull;

public record UpdateOrderStatusRequest(@NotNull(message = "status is required") OrderStatus status) {
}
