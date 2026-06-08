package com.doims.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.doims.entity.OrderEntity;
import com.doims.entity.OrderStatus;
import com.doims.entity.Product;
import com.doims.repository.OrderRepository;
import com.doims.repository.ProductRepository;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class InventoryServiceTest {

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private ProductRepository productRepository;

    @Mock
    private StockCacheService stockCacheService;

    @InjectMocks
    private InventoryService inventoryService;

    @Test
    void reserveStockMarksOrderPlacedWhenConditionalUpdateSucceeds() {
        UUID orderId = UUID.randomUUID();
        OrderEntity order = new OrderEntity("customer-1", 1L, 2);
        Product product = new Product("SKU-1", "Test Product", 8);

        when(orderRepository.findById(orderId)).thenReturn(Optional.of(order));
        when(productRepository.reserveStock(eq(1L), eq(2), any(Instant.class))).thenReturn(1);
        when(productRepository.findById(1L)).thenReturn(Optional.of(product));

        inventoryService.reserveStockForOrder(orderId, 1L, 2);

        assertThat(order.getStatus()).isEqualTo(OrderStatus.PLACED);
        assertThat(order.getStatusReason()).isEqualTo("Inventory reserved");
        verify(orderRepository).save(order);
        verify(stockCacheService).refresh(product);
    }

    @Test
    void reserveStockMarksOrderFailedWhenStockIsInsufficient() {
        UUID orderId = UUID.randomUUID();
        OrderEntity order = new OrderEntity("customer-1", 1L, 4);
        Product product = new Product("SKU-1", "Test Product", 1);

        when(orderRepository.findById(orderId)).thenReturn(Optional.of(order));
        when(productRepository.reserveStock(eq(1L), eq(4), any(Instant.class))).thenReturn(0);
        when(productRepository.findById(1L)).thenReturn(Optional.of(product));

        inventoryService.reserveStockForOrder(orderId, 1L, 4);

        assertThat(order.getStatus()).isEqualTo(OrderStatus.FAILED);
        assertThat(order.getStatusReason()).isEqualTo("Insufficient stock");
        verify(orderRepository).save(order);
        verify(stockCacheService).refresh(product);
    }

    @Test
    void reserveStockSkipsOrdersThatAreNoLongerPending() {
        UUID orderId = UUID.randomUUID();
        OrderEntity order = new OrderEntity("customer-1", 1L, 2);
        order.markCancelled("Cancelled by customer");

        when(orderRepository.findById(orderId)).thenReturn(Optional.of(order));

        inventoryService.reserveStockForOrder(orderId, 1L, 2);

        verify(productRepository, never()).reserveStock(any(), any(Integer.class), any(Instant.class));
        verify(orderRepository, never()).save(order);
    }
}
