package io.shopflow.product.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.shopflow.product.dto.ProductResponse;
import io.shopflow.product.service.ProductService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.serializer.GenericJackson2JsonRedisSerializer;
import org.springframework.data.redis.serializer.Jackson2JsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializationContext;
import org.springframework.data.redis.serializer.StringRedisSerializer;

import java.time.Duration;

@Configuration
@ConditionalOnProperty(name = "spring.cache.type", havingValue = "redis", matchIfMissing = true)
public class CacheConfig {

    /**
     * Values are stored as JSON rather than Java-serialised blobs: readable with redis-cli, and
     * not tied to a class's serialVersionUID across deployments.
     *
     * <p>The {@code products} cache gets a serializer bound to {@link ProductResponse}. The
     * generic serializer would be wrong here: handed the application's own ObjectMapper it writes
     * no type information, so a cache hit comes back as a {@code LinkedHashMap} and the caller
     * fails with a {@link ClassCastException} — and {@code ProductResponse} is a record, so
     * polymorphic typing would not fix it either. Naming the type is both safe and readable,
     * because this cache only ever holds one kind of value.
     */
    @Bean
    public RedisCacheManager cacheManager(RedisConnectionFactory connectionFactory,
                                         ObjectMapper objectMapper) {

        RedisCacheConfiguration defaults = RedisCacheConfiguration.defaultCacheConfig()
                .entryTtl(Duration.ofMinutes(10))
                .disableCachingNullValues()
                .prefixCacheNameWith("shopflow:")
                .serializeKeysWith(RedisSerializationContext.SerializationPair
                        .fromSerializer(new StringRedisSerializer()))
                .serializeValuesWith(RedisSerializationContext.SerializationPair
                        .fromSerializer(new GenericJackson2JsonRedisSerializer()));

        RedisCacheConfiguration productCache = defaults
                .entryTtl(Duration.ofMinutes(5))
                .serializeValuesWith(RedisSerializationContext.SerializationPair
                        .fromSerializer(new Jackson2JsonRedisSerializer<>(
                                objectMapper, ProductResponse.class)));

        return RedisCacheManager.builder(connectionFactory)
                .cacheDefaults(defaults)
                .withCacheConfiguration(ProductService.CACHE_PRODUCTS, productCache)
                .build();
    }
}
