package io.shopflow.product.service;

import io.shopflow.product.domain.InsufficientStockException;
import io.shopflow.product.domain.Product;
import io.shopflow.product.domain.ProductNotFoundException;
import io.shopflow.product.domain.ProductRepository;
import io.shopflow.product.dto.CreateProductRequest;
import io.shopflow.product.dto.ProductResponse;
import io.shopflow.product.dto.ReserveStockRequest;
import io.shopflow.product.dto.StockCheckRequest;
import io.shopflow.product.dto.StockCheckResponse;
import io.shopflow.product.dto.UpdateProductRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class ProductService {

    private static final Logger log = LoggerFactory.getLogger(ProductService.class);

    public static final String CACHE_PRODUCTS = "products";

    private final ProductRepository products;

    public ProductService(ProductRepository products) {
        this.products = products;
    }

    /**
     * Single product lookup, cached in Redis under its SKU. The cache is evicted whenever the
     * product is updated or its stock changes, so a stale price is never quoted.
     */
    @Cacheable(cacheNames = CACHE_PRODUCTS, key = "#sku")
    @Transactional(readOnly = true)
    public ProductResponse findBySku(String sku) {
        return products.findBySku(sku)
                .map(ProductResponse::from)
                .orElseThrow(() -> new ProductNotFoundException(sku));
    }

    /** Catalogue listing, optionally narrowed by category or a free-text term. */
    @Transactional(readOnly = true)
    public Page<ProductResponse> list(String category, String search, Pageable pageable) {
        Page<Product> page;
        if (search != null && !search.isBlank()) {
            page = products.search(search.trim(), pageable);
        } else if (category != null && !category.isBlank()) {
            page = products.findByActiveTrueAndCategoryIgnoreCase(category.trim(), pageable);
        } else {
            page = products.findByActiveTrue(pageable);
        }
        return page.map(ProductResponse::from);
    }

    @Transactional
    public ProductResponse create(CreateProductRequest request) {
        if (products.existsBySku(request.sku())) {
            throw new DuplicateSkuException(request.sku());
        }
        Product product = Product.create(
                request.sku(),
                request.name().trim(),
                request.description(),
                request.price(),
                request.currencyOrDefault(),
                request.stockQuantity(),
                request.category().trim());

        Product saved = products.save(product);
        log.info("Created product sku={} id={}", saved.getSku(), saved.getId());
        return ProductResponse.from(saved);
    }

    @CacheEvict(cacheNames = CACHE_PRODUCTS, key = "#sku")
    @Transactional
    public ProductResponse update(String sku, UpdateProductRequest request) {
        Product product = products.findBySku(sku)
                .orElseThrow(() -> new ProductNotFoundException(sku));

        product.updateDetails(request.name().trim(), request.description(), request.price(),
                request.category().trim());

        return ProductResponse.from(product);
    }

    @CacheEvict(cacheNames = CACHE_PRODUCTS, key = "#sku")
    @Transactional
    public ProductResponse adjustStock(String sku, int newQuantity) {
        Product product = products.findBySku(sku)
                .orElseThrow(() -> new ProductNotFoundException(sku));
        product.setStockQuantity(newQuantity);
        log.info("Stock for sku={} set to {}", sku, newQuantity);
        return ProductResponse.from(product);
    }

    @CacheEvict(cacheNames = CACHE_PRODUCTS, key = "#sku")
    @Transactional
    public void deactivate(String sku) {
        Product product = products.findBySku(sku)
                .orElseThrow(() -> new ProductNotFoundException(sku));
        product.deactivate();
        log.info("Deactivated product sku={}", sku);
    }

    /**
     * Read-only availability and pricing check. Called by {@code order-service} before an order
     * is created, so it never changes stock.
     */
    @Transactional(readOnly = true)
    public StockCheckResponse checkStock(StockCheckRequest request) {
        Map<String, Product> bySku = loadBySku(request.lines().stream().map(StockCheckRequest.Line::sku).toList());

        List<StockCheckResponse.Line> lines = request.lines().stream()
                .map(line -> {
                    Product product = bySku.get(line.sku());
                    if (product == null) {
                        return new StockCheckResponse.Line(
                                line.sku(), null, line.quantity(), 0, false, null, null);
                    }
                    return new StockCheckResponse.Line(
                            product.getSku(),
                            product.getName(),
                            line.quantity(),
                            product.getStockQuantity(),
                            product.hasStockFor(line.quantity()),
                            product.getPrice(),
                            product.getCurrency());
                })
                .toList();

        return StockCheckResponse.of(lines);
    }

    /**
     * Commits the stock decrement for an order. Every line is taken under a row lock inside one
     * transaction: if any line is short, the whole reservation rolls back, so an order can never
     * be half-reserved.
     *
     * @throws InsufficientStockException if any line cannot be fulfilled
     * @throws ProductNotFoundException   if any SKU is unknown
     */
    @CacheEvict(cacheNames = CACHE_PRODUCTS, allEntries = true)
    @Transactional
    public void reserveStock(ReserveStockRequest request) {
        // Sorting by SKU gives every caller the same lock order, which rules out deadlocks
        // between two orders that contain the same two products.
        List<ReserveStockRequest.Line> ordered = request.lines().stream()
                .sorted((a, b) -> a.sku().compareTo(b.sku()))
                .toList();

        for (ReserveStockRequest.Line line : ordered) {
            Product product = products.findBySkuForUpdate(line.sku())
                    .orElseThrow(() -> new ProductNotFoundException(line.sku()));
            product.reserveStock(line.quantity());
        }

        log.info("Reserved stock for order={} lines={}", request.orderNumber(), ordered.size());
    }

    /** Returns stock after a cancellation, mirroring {@link #reserveStock}. */
    @CacheEvict(cacheNames = CACHE_PRODUCTS, allEntries = true)
    @Transactional
    public void releaseStock(ReserveStockRequest request) {
        for (ReserveStockRequest.Line line : request.lines()) {
            Product product = products.findBySkuForUpdate(line.sku())
                    .orElseThrow(() -> new ProductNotFoundException(line.sku()));
            product.releaseStock(line.quantity());
        }
        log.info("Released stock for order={}", request.orderNumber());
    }

    private Map<String, Product> loadBySku(List<String> skus) {
        Map<String, Product> bySku = new LinkedHashMap<>();
        for (Product product : products.findBySkuIn(skus)) {
            bySku.put(product.getSku(), product);
        }
        return bySku;
    }
}
