package com.doims.dto;

import com.doims.entity.OrderEntity;
import com.doims.entity.OrderStatus;
import java.time.Instant;
import java.util.UUID;

public record OrderResponse(
    UUID id,
    String customerId,
    Long productId,
    int quantity,
    OrderStatus status,
    String statusReason,
    Instant createdAt,
    Instant updatedAt,
    Instant placedAt,
    Instant cancelledAt
) {
    public static OrderResponse from(OrderEntity order) {
        return new OrderResponse(
            order.getId(),
            order.getCustomerId(),
            order.getProductId(),
            order.getQuantity(),
            order.getStatus(),
            order.getStatusReason(),
            order.getCreatedAt(),
            order.getUpdatedAt(),
            order.getPlacedAt(),
            order.getCancelledAt()
        );
    }
}
