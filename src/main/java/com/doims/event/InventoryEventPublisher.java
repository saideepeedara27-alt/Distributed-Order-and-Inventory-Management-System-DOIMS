package com.doims.event;

import com.doims.config.InventoryStreamProperties;
import java.util.Map;
import java.util.UUID;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

@Component
public class InventoryEventPublisher {

    public static final String RESERVE_STOCK = "RESERVE_STOCK";

    private final StringRedisTemplate redisTemplate;
    private final InventoryStreamProperties properties;

    public InventoryEventPublisher(StringRedisTemplate redisTemplate, InventoryStreamProperties properties) {
        this.redisTemplate = redisTemplate;
        this.properties = properties;
    }

    public void publishReservation(UUID orderId, Long productId, int quantity, int attempt) {
        redisTemplate.opsForStream().add(properties.getStreamKey(), Map.of(
            "eventType", RESERVE_STOCK,
            "orderId", orderId.toString(),
            "productId", productId.toString(),
            "quantity", Integer.toString(quantity),
            "attempt", Integer.toString(attempt)
        ));
    }
}
