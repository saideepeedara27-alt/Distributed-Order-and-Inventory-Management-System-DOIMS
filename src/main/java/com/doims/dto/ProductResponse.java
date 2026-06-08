package com.doims.dto;

import com.doims.entity.Product;
import java.time.Instant;

public record ProductResponse(
    Long id,
    String sku,
    String name,
    int stock,
    Instant createdAt,
    Instant updatedAt
) {
    public static ProductResponse from(Product product) {
        return new ProductResponse(
            product.getId(),
            product.getSku(),
            product.getName(),
            product.getStock(),
            product.getCreatedAt(),
            product.getUpdatedAt()
        );
    }
}
