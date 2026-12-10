package io.shopflow.product.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** The stock rules live on the entity, so they are tested without Spring or a database. */
class ProductTest {

    private Product productWithStock(int stock) {
        return Product.create("SKU-TEST-1", "Test product", "A product used in tests",
                new BigDecimal("199.99"), "EGP", stock, "testing");
    }

    @Test
    @DisplayName("reserving stock reduces the available quantity")
    void reserveReducesStock() {
        Product product = productWithStock(10);

        product.reserveStock(3);

        assertThat(product.getStockQuantity()).isEqualTo(7);
    }

    @Test
    @DisplayName("reserving the entire remaining stock is allowed")
    void reserveExactlyAllStock() {
        Product product = productWithStock(4);

        product.reserveStock(4);

        assertThat(product.getStockQuantity()).isZero();
        assertThat(product.hasStockFor(1)).isFalse();
    }

    @Test
    @DisplayName("reserving more than is available is refused and leaves stock untouched")
    void reserveBeyondStockFails() {
        Product product = productWithStock(2);

        assertThatThrownBy(() -> product.reserveStock(5))
                .isInstanceOf(InsufficientStockException.class)
                .hasMessageContaining("Only 2 item(s)");

        assertThat(product.getStockQuantity()).isEqualTo(2);
    }

    @Test
    @DisplayName("a zero or negative reservation is a programming error, not a business case")
    void reserveNonPositiveIsRejected() {
        Product product = productWithStock(5);

        assertThatThrownBy(() -> product.reserveStock(0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> product.reserveStock(-1))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("releasing stock puts items back")
    void releaseIncreasesStock() {
        Product product = productWithStock(1);

        product.releaseStock(4);

        assertThat(product.getStockQuantity()).isEqualTo(5);
    }

    @Test
    @DisplayName("a deactivated product reports no availability even while stock remains")
    void deactivatedProductIsUnavailable() {
        Product product = productWithStock(10);

        product.deactivate();

        assertThat(product.isActive()).isFalse();
        assertThat(product.hasStockFor(1)).isFalse();
    }

    @Test
    @DisplayName("stock cannot be set to a negative number")
    void stockCannotGoNegative() {
        Product product = productWithStock(5);

        assertThatThrownBy(() -> product.setStockQuantity(-3))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
