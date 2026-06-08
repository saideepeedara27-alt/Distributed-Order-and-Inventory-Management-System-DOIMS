package com.doims.service;

import com.doims.config.StockCacheProperties;
import com.doims.entity.Product;
import com.doims.exception.NotFoundException;
import com.doims.repository.ProductRepository;
import java.time.Duration;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.RedisSystemException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

@Service
public class StockCacheService {

    private static final Logger log = LoggerFactory.getLogger(StockCacheService.class);

    private final StringRedisTemplate redisTemplate;
    private final ProductRepository productRepository;
    private final StockCacheProperties properties;

    public StockCacheService(
        StringRedisTemplate redisTemplate,
        ProductRepository productRepository,
        StockCacheProperties properties
    ) {
        this.redisTemplate = redisTemplate;
        this.productRepository = productRepository;
        this.properties = properties;
    }

    public int getStock(Long productId) {
        return getCachedStock(productId).orElseGet(() -> {
            Product product = productRepository.findById(productId)
                .orElseThrow(() -> new NotFoundException("Product %d was not found".formatted(productId)));
            putStock(productId, product.getStock());
            return product.getStock();
        });
    }

    public Optional<Integer> getCachedStock(Long productId) {
        try {
            String value = redisTemplate.opsForValue().get(cacheKey(productId));
            if (value == null) {
                return Optional.empty();
            }
            return Optional.of(Integer.parseInt(value));
        } catch (NumberFormatException ex) {
            evict(productId);
            return Optional.empty();
        } catch (RedisConnectionFailureException | RedisSystemException ex) {
            log.warn("Stock cache read failed for product {}", productId);
            return Optional.empty();
        }
    }

    public void putStock(Long productId, int stock) {
        try {
            String key = cacheKey(productId);
            String value = Integer.toString(stock);
            if (properties.getTtlSeconds() > 0) {
                redisTemplate.opsForValue().set(key, value, Duration.ofSeconds(properties.getTtlSeconds()));
            } else {
                redisTemplate.opsForValue().set(key, value);
            }
        } catch (RedisConnectionFailureException | RedisSystemException ex) {
            log.warn("Stock cache write failed for product {}", productId);
        }
    }

    public void refresh(Product product) {
        putStock(product.getId(), product.getStock());
    }

    public void evict(Long productId) {
        try {
            redisTemplate.delete(cacheKey(productId));
        } catch (RedisConnectionFailureException | RedisSystemException ex) {
            log.warn("Stock cache eviction failed for product {}", productId);
        }
    }

    private String cacheKey(Long productId) {
        return "stock:%d".formatted(productId);
    }
}
