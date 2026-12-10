package io.shopflow.product.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/** Commits the stock decrement for a confirmed order. */
public record ReserveStockRequest(

        @NotBlank(message = "orderNumber is required")
        String orderNumber,

        @NotEmpty(message = "at least one line is required")
        @Valid
        List<Line> lines
) {

    public record Line(
            @NotBlank String sku,
            @NotNull @Min(1) Integer quantity
    ) {
    }
}
