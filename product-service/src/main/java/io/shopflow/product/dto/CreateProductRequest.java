package io.shopflow.product.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record CreateProductRequest(

        @NotBlank(message = "sku is required")
        @Pattern(regexp = "^[A-Z0-9-]{3,40}$",
                message = "sku must be 3-40 characters of uppercase letters, digits or hyphens")
        String sku,

        @NotBlank(message = "name is required")
        @Size(max = 200)
        String name,

        @Size(max = 2000)
        String description,

        @NotNull(message = "price is required")
        @DecimalMin(value = "0.01", message = "price must be greater than zero")
        @Digits(integer = 10, fraction = 2, message = "price may have at most 2 decimal places")
        BigDecimal price,

        @Pattern(regexp = "^[A-Z]{3}$", message = "currency must be a 3-letter ISO code")
        String currency,

        @NotNull(message = "stockQuantity is required")
        @Min(value = 0, message = "stockQuantity cannot be negative")
        Integer stockQuantity,

        @NotBlank(message = "category is required")
        @Size(max = 60)
        String category
) {

    /** Defaults the currency so simple requests do not have to send it. */
    public String currencyOrDefault() {
        return currency == null || currency.isBlank() ? "EGP" : currency;
    }
}
