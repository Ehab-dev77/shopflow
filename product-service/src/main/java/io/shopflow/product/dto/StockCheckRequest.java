package io.shopflow.product.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/**
 * Asked by {@code order-service} before an order is accepted: are all these lines available,
 * and at what price?
 */
public record StockCheckRequest(

        @NotEmpty(message = "at least one line is required")
        @Valid
        List<Line> lines
) {

    public record Line(
            @NotBlank(message = "sku is required") String sku,
            @NotNull @Min(value = 1, message = "quantity must be at least 1") Integer quantity
    ) {
    }
}
