package com.doims.service;

import com.doims.dto.CreateOrderRequest;
import com.doims.dto.DashboardResponse;
import com.doims.dto.OrderResponse;
import com.doims.dto.ProductResponse;
import com.doims.entity.OrderEntity;
import com.doims.entity.OrderStatus;
import com.doims.entity.Product;
import com.doims.event.InventoryEventPublisher;
import com.doims.exception.InvalidOperationException;
import com.doims.exception.NotFoundException;
import com.doims.repository.OrderRepository;
import com.doims.repository.ProductRepository;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.RedisSystemException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrderService {

    private final OrderRepository orderRepository;
    private final ProductRepository productRepository;
    private final StockCacheService stockCacheService;
    private final InventoryEventPublisher inventoryEventPublisher;

    public OrderService(
        OrderRepository orderRepository,
        ProductRepository productRepository,
        StockCacheService stockCacheService,
        InventoryEventPublisher inventoryEventPublisher
    ) {
        this.orderRepository = orderRepository;
        this.productRepository = productRepository;
        this.stockCacheService = stockCacheService;
        this.inventoryEventPublisher = inventoryEventPublisher;
    }

    public OrderResponse placeOrder(CreateOrderRequest request) {
        if (!productRepository.existsById(request.productId())) {
            throw new NotFoundException("Product %d was not found".formatted(request.productId()));
        }

        int visibleStock = stockCacheService.getStock(request.productId());
        if (visibleStock < request.quantity()) {
            OrderEntity failedOrder = new OrderEntity(request.customerId(), request.productId(), request.quantity());
            failedOrder.markFailed("Insufficient stock");
            return OrderResponse.from(orderRepository.save(failedOrder));
        }

        OrderEntity order = orderRepository.save(new OrderEntity(
            request.customerId().trim(),
            request.productId(),
            request.quantity()
        ));

        try {
            inventoryEventPublisher.publishReservation(order.getId(), request.productId(), request.quantity(), 0);
            return OrderResponse.from(order);
        } catch (RedisConnectionFailureException | RedisSystemException ex) {
            order.markFailed("Inventory queue unavailable");
            return OrderResponse.from(orderRepository.save(order));
        }
    }

    @Transactional(readOnly = true)
    public List<OrderResponse> listOrders() {
        return orderRepository.findTop25ByOrderByCreatedAtDesc().stream()
            .map(OrderResponse::from)
            .toList();
    }

    @Transactional(readOnly = true)
    public OrderResponse getOrder(UUID orderId) {
        return orderRepository.findById(orderId)
            .map(OrderResponse::from)
            .orElseThrow(() -> new NotFoundException("Order %s was not found".formatted(orderId)));
    }

    @Transactional
    public OrderResponse cancelOrder(UUID orderId) {
        OrderEntity order = orderRepository.findById(orderId)
            .orElseThrow(() -> new NotFoundException("Order %s was not found".formatted(orderId)));

        if (order.getStatus() == OrderStatus.CANCELLED) {
            return OrderResponse.from(order);
        }
        if (order.getStatus() == OrderStatus.FAILED) {
            throw new InvalidOperationException("Failed orders cannot be cancelled");
        }
        if (order.getStatus() == OrderStatus.PENDING) {
            order.markCancelled("Cancelled before inventory reservation");
            return OrderResponse.from(orderRepository.save(order));
        }

        int updated = productRepository.releaseStock(order.getProductId(), order.getQuantity(), Instant.now());
        if (updated == 0) {
            throw new NotFoundException("Product %d was not found".formatted(order.getProductId()));
        }
        Product product = productRepository.findById(order.getProductId())
            .orElseThrow(() -> new NotFoundException("Product %d was not found".formatted(order.getProductId())));
        order.markCancelled("Cancelled and stock released");
        stockCacheService.refresh(product);
        return OrderResponse.from(orderRepository.save(order));
    }

    @Transactional(readOnly = true)
    public DashboardResponse dashboard() {
        List<ProductResponse> products = productRepository.findAll().stream()
            .sorted(Comparator.comparing(Product::getId))
            .map(ProductResponse::from)
            .toList();
        List<OrderResponse> recentOrders = orderRepository.findTop25ByOrderByCreatedAtDesc().stream()
            .map(OrderResponse::from)
            .toList();

        return new DashboardResponse(
            orderRepository.count(),
            orderRepository.countByStatus(OrderStatus.PLACED),
            orderRepository.countByStatus(OrderStatus.FAILED),
            orderRepository.countByStatus(OrderStatus.CANCELLED),
            orderRepository.countByStatus(OrderStatus.PENDING),
            products,
            recentOrders
        );
    }
}
