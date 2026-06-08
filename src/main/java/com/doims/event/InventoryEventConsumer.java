package com.doims.event;

import com.doims.config.InventoryStreamProperties;
import com.doims.service.InventoryService;
import jakarta.annotation.PostConstruct;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.RedisSystemException;
import org.springframework.data.redis.connection.stream.Consumer;
import org.springframework.data.redis.connection.stream.MapRecord;
import org.springframework.data.redis.connection.stream.ReadOffset;
import org.springframework.data.redis.connection.stream.RecordId;
import org.springframework.data.redis.connection.stream.StreamOffset;
import org.springframework.data.redis.connection.stream.StreamReadOptions;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class InventoryEventConsumer {

    private static final Logger log = LoggerFactory.getLogger(InventoryEventConsumer.class);

    private final StringRedisTemplate redisTemplate;
    private final InventoryStreamProperties properties;
    private final InventoryService inventoryService;
    private final InventoryEventPublisher eventPublisher;
    private volatile boolean consumerGroupReady;

    public InventoryEventConsumer(
        StringRedisTemplate redisTemplate,
        InventoryStreamProperties properties,
        InventoryService inventoryService,
        InventoryEventPublisher eventPublisher
    ) {
        this.redisTemplate = redisTemplate;
        this.properties = properties;
        this.inventoryService = inventoryService;
        this.eventPublisher = eventPublisher;
    }

    @PostConstruct
    void ensureConsumerGroup() {
        try {
            if (Boolean.FALSE.equals(redisTemplate.hasKey(properties.getStreamKey()))) {
                redisTemplate.opsForStream().add(properties.getStreamKey(), Map.of("eventType", "BOOTSTRAP"));
            }
            redisTemplate.opsForStream().createGroup(
                properties.getStreamKey(),
                ReadOffset.latest(),
                properties.getConsumerGroup()
            );
            consumerGroupReady = true;
        } catch (RedisSystemException ex) {
            if (isConsumerGroupAlreadyCreated(ex)) {
                consumerGroupReady = true;
            } else {
                log.warn("Could not create Redis Stream consumer group: {}", ex.getMessage());
            }
        } catch (RedisConnectionFailureException ex) {
            log.warn("Redis is unavailable; inventory worker will retry on the next poll");
        }
    }

    @Scheduled(fixedDelay = 250)
    public void pollInventoryEvents() {
        try {
            if (!consumerGroupReady) {
                ensureConsumerGroup();
                if (!consumerGroupReady) {
                    return;
                }
            }

            List<MapRecord<String, Object, Object>> records = redisTemplate.opsForStream().read(
                Consumer.from(properties.getConsumerGroup(), properties.getConsumerName()),
                StreamReadOptions.empty().count(10).block(Duration.ofMillis(200)),
                StreamOffset.create(properties.getStreamKey(), ReadOffset.lastConsumed())
            );

            if (records == null || records.isEmpty()) {
                return;
            }

            for (MapRecord<String, Object, Object> record : records) {
                handleRecord(record);
            }
        } catch (RedisConnectionFailureException | RedisSystemException ex) {
            log.warn("Redis Stream polling failed: {}", ex.getMessage());
        }
    }

    private void handleRecord(MapRecord<String, Object, Object> record) {
        try {
            Map<Object, Object> values = record.getValue();
            String eventType = value(values, "eventType");
            if (!InventoryEventPublisher.RESERVE_STOCK.equals(eventType)) {
                acknowledge(record.getId());
                return;
            }

            UUID orderId = UUID.fromString(value(values, "orderId"));
            Long productId = Long.valueOf(value(values, "productId"));
            int quantity = Integer.parseInt(value(values, "quantity"));
            int attempt = Integer.parseInt(value(values, "attempt"));

            try {
                inventoryService.reserveStockForOrder(orderId, productId, quantity);
            } catch (RuntimeException ex) {
                retryOrFail(orderId, productId, quantity, attempt, ex);
            } finally {
                acknowledge(record.getId());
            }
        } catch (RuntimeException ex) {
            log.warn("Dropping malformed inventory event {}: {}", record.getId(), ex.getMessage());
            acknowledge(record.getId());
        }
    }

    private void retryOrFail(UUID orderId, Long productId, int quantity, int attempt, RuntimeException ex) {
        if (attempt >= properties.getMaxRetries()) {
            inventoryService.failPendingOrder(orderId, "Inventory update failed after retries");
            log.warn("Order {} failed after inventory retries: {}", orderId, ex.getMessage());
            return;
        }

        sleepBeforeRetry();
        eventPublisher.publishReservation(orderId, productId, quantity, attempt + 1);
        log.warn("Retrying inventory update for order {} after failure: {}", orderId, ex.getMessage());
    }

    private void sleepBeforeRetry() {
        try {
            Thread.sleep(properties.getRetryDelayMs());
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
    }

    private void acknowledge(RecordId recordId) {
        redisTemplate.opsForStream().acknowledge(
            properties.getStreamKey(),
            properties.getConsumerGroup(),
            recordId
        );
    }

    private String value(Map<Object, Object> values, String key) {
        Object value = values.get(key);
        if (value == null) {
            throw new IllegalArgumentException("Missing field " + key);
        }
        return value.toString();
    }

    private boolean isConsumerGroupAlreadyCreated(Throwable ex) {
        Throwable current = ex;
        while (current != null) {
            String message = current.getMessage();
            if (message != null && message.contains("BUSYGROUP")) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }
}
