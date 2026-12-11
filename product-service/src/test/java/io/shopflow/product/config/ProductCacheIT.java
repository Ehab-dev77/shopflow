package io.shopflow.product.config;

import io.shopflow.product.domain.Product;
import io.shopflow.product.domain.ProductRepository;
import io.shopflow.product.dto.ProductResponse;
import io.shopflow.product.service.ProductService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cache.CacheManager;
import org.springframework.test.context.ActiveProfiles;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.net.Socket;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Round-trips a product through a real Redis.
 *
 * <p>This exists because of a bug that no other test could catch: the cache was configured with
 * the generic JSON serializer and the application's own ObjectMapper, which writes no type
 * information, so the first call cached fine and every later call came back as a
 * {@code LinkedHashMap} and blew up with a {@link ClassCastException}. Every other test uses the
 * in-memory cache, which stores the object itself and so can never see it.
 *
 * <p>Skipped when no Redis is listening, so a contributor without Redis is not blocked; CI starts
 * one as a service container.
 */
@SpringBootTest
@ActiveProfiles("redis-test")
class ProductCacheIT {

    private static final String SKU = "CACHE-TEST-1";

    @Autowired
    private ProductService productService;

    @Autowired
    private ProductRepository products;

    @Autowired
    private CacheManager cacheManager;

    @BeforeEach
    void seed() {
        assumeTrue(redisIsReachable(), "no Redis listening on localhost:6379");

        var cache = cacheManager.getCache(ProductService.CACHE_PRODUCTS);
        if (cache != null) {
            cache.clear();
        }
        products.deleteAll();
        products.save(Product.create(SKU, "Cached product", "Stored in Redis between calls",
                new BigDecimal("1234.56"), "EGP", 9, "testing"));
    }

    @Test
    @DisplayName("a cached product comes back as a ProductResponse, not as a map")
    void cacheHitReturnsTypedValue() {
        ProductResponse first = productService.findBySku(SKU);

        // The second call is served from Redis: this is the one that used to fail.
        ProductResponse second = productService.findBySku(SKU);

        assertThat(second).isEqualTo(first);
        assertThat(second.sku()).isEqualTo(SKU);
        assertThat(second.price()).isEqualByComparingTo(new BigDecimal("1234.56"));
        assertThat(second.stockQuantity()).isEqualTo(9);
    }

    @Test
    @DisplayName("the value really is in Redis and typed correctly there")
    void valueIsStoredInRedis() {
        productService.findBySku(SKU);

        Object cached = cacheManager.getCache(ProductService.CACHE_PRODUCTS).get(SKU).get();

        assertThat(cached)
                .as("a cache entry that deserialises to a Map is the bug this test guards")
                .isInstanceOf(ProductResponse.class);
    }

    @Test
    @DisplayName("updating a product evicts it, so the next read is not a stale price")
    void updateEvictsCachedValue() {
        assertThat(productService.findBySku(SKU).price()).isEqualByComparingTo("1234.56");

        productService.adjustStock(SKU, 99);

        assertThat(productService.findBySku(SKU).stockQuantity())
                .as("the cache must have been evicted by the stock change")
                .isEqualTo(99);
    }

    private static boolean redisIsReachable() {
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress("localhost", 6379), 300);
            return true;
        } catch (IOException e) {
            return false;
        }
    }
}
