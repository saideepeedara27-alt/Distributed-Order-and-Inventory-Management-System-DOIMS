package com.doims.service;

import com.doims.entity.OrderEntity;
import com.doims.entity.OrderStatus;
import com.doims.entity.Product;
import com.doims.repository.OrderRepository;
import com.doims.repository.ProductRepository;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InventoryService {

    private final OrderRepository orderRepository;
    private final ProductRepository productRepository;
    private final StockCacheService stockCacheService;

    public InventoryService(
        OrderRepository orderRepository,
        ProductRepository productRepository,
        StockCacheService stockCacheService
    ) {
        this.orderRepository = orderRepository;
        this.productRepository = productRepository;
        this.stockCacheService = stockCacheService;
    }

    @Transactional
    public void reserveStockForOrder(UUID orderId, Long productId, int quantity) {
        OrderEntity order = orderRepository.findById(orderId)
            .orElseThrow(() -> new IllegalStateException("Order %s was not found".formatted(orderId)));

        if (order.getStatus() != OrderStatus.PENDING) {
            return;
        }

        if (!order.getProductId().equals(productId) || !order.getQuantity().equals(quantity)) {
            order.markFailed("Inventory event did not match the order");
            orderRepository.save(order);
            return;
        }

        int updated = productRepository.reserveStock(productId, quantity, Instant.now());
        if (updated == 1) {
            Product product = productRepository.findById(productId)
                .orElseThrow(() -> new IllegalStateException("Product %d disappeared".formatted(productId)));
            order.markPlaced();
            orderRepository.save(order);
            stockCacheService.refresh(product);
            return;
        }

        productRepository.findById(productId).ifPresent(stockCacheService::refresh);
        order.markFailed("Insufficient stock");
        orderRepository.save(order);
    }

    @Transactional
    public void failPendingOrder(UUID orderId, String reason) {
        orderRepository.findById(orderId)
            .filter(order -> order.getStatus() == OrderStatus.PENDING)
            .ifPresent(order -> {
                order.markFailed(reason);
                orderRepository.save(order);
            });
    }
}
