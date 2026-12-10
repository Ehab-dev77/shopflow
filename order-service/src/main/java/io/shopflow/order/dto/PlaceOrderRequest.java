package io.shopflow.order.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record PlaceOrderRequest(

        @NotEmpty(message = "an order must contain at least one item")
        @Size(max = 50, message = "an order may contain at most 50 lines")
        @Valid
        List<Line> items,

        @NotBlank(message = "shippingAddress is required")
        @Size(max = 500)
        String shippingAddress
) {

    public record Line(

            @NotBlank(message = "sku is required")
            String sku,

            @NotNull(message = "quantity is required")
            @Min(value = 1, message = "quantity must be at least 1")
            @Max(value = 100, message = "quantity may not exceed 100 per line")
            Integer quantity
    ) {
    }
}
