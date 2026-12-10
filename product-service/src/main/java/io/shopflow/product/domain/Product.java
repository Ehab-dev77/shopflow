package io.shopflow.product.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "products")
public class Product {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Stable business identifier, safe to show to customers and to quote in orders. */
    @Column(nullable = false, unique = true, length = 40)
    private String sku;

    @Column(nullable = false, length = 200)
    private String name;

    @Column(length = 2000)
    private String description;

    /** Stored with an explicit scale: money must never be a floating point number. */
    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal price;

    @Column(nullable = false, length = 3)
    private String currency = "EGP";

    @Column(name = "stock_quantity", nullable = false)
    private int stockQuantity;

    @Column(nullable = false, length = 60)
    private String category;

    @Column(nullable = false)
    private boolean active = true;

    /**
     * Optimistic lock. Two concurrent orders for the last item in stock would otherwise both
     * succeed; with a version column the second write fails and is retried or rejected.
     */
    @Version
    private Long version;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    protected Product() {
        // Required by JPA.
    }

    private Product(String sku, String name, String description, BigDecimal price,
                    String currency, int stockQuantity, String category) {
        this.sku = sku;
        this.name = name;
        this.description = description;
        this.price = price;
        this.currency = currency;
        this.stockQuantity = stockQuantity;
        this.category = category;
        this.active = true;
    }

    public static Product create(String sku, String name, String description, BigDecimal price,
                                 String currency, int stockQuantity, String category) {
        return new Product(sku, name, description, price, currency, stockQuantity, category);
    }

    /**
     * Removes {@code quantity} items from stock.
     *
     * @throws InsufficientStockException when fewer items are available than requested
     */
    public void reserveStock(int quantity) {
        if (quantity <= 0) {
            throw new IllegalArgumentException("Quantity to reserve must be positive, got " + quantity);
        }
        if (quantity > stockQuantity) {
            throw new InsufficientStockException(sku, quantity, stockQuantity);
        }
        this.stockQuantity -= quantity;
        touch();
    }

    /** Returns items to stock, for example after a cancelled order. */
    public void releaseStock(int quantity) {
        if (quantity <= 0) {
            throw new IllegalArgumentException("Quantity to release must be positive, got " + quantity);
        }
        this.stockQuantity += quantity;
        touch();
    }

    public boolean hasStockFor(int quantity) {
        return active && stockQuantity >= quantity;
    }

    public void updateDetails(String name, String description, BigDecimal price, String category) {
        this.name = name;
        this.description = description;
        this.price = price;
        this.category = category;
        touch();
    }

    public void setStockQuantity(int stockQuantity) {
        if (stockQuantity < 0) {
            throw new IllegalArgumentException("Stock quantity cannot be negative");
        }
        this.stockQuantity = stockQuantity;
        touch();
    }

    public void deactivate() {
        this.active = false;
        touch();
    }

    private void touch() {
        this.updatedAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public String getSku() {
        return sku;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public String getCurrency() {
        return currency;
    }

    public int getStockQuantity() {
        return stockQuantity;
    }

    public String getCategory() {
        return category;
    }

    public boolean isActive() {
        return active;
    }

    public Long getVersion() {
        return version;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
