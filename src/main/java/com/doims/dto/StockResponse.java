package com.doims.dto;

public record StockResponse(
    Long productId,
    String sku,
    String name,
    int databaseStock,
    Integer cachedStock
) {
}
