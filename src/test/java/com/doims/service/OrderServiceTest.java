package com.doims.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.doims.dto.CreateOrderRequest;
import com.doims.dto.OrderResponse;
import com.doims.entity.OrderEntity;
import com.doims.entity.OrderStatus;
import com.doims.event.InventoryEventPublisher;
import com.doims.repository.OrderRepository;
import com.doims.repository.ProductRepository;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private ProductRepository productRepository;

    @Mock
    private StockCacheService stockCacheService;

    @Mock
    private InventoryEventPublisher inventoryEventPublisher;

    @InjectMocks
    private OrderService orderService;

    @Test
    void placeOrderPersistsPendingOrderAndPublishesInventoryEvent() {
        UUID generatedOrderId = UUID.randomUUID();
        CreateOrderRequest request = new CreateOrderRequest("customer-1", 1L, 2);

        when(productRepository.existsById(1L)).thenReturn(true);
        when(stockCacheService.getStock(1L)).thenReturn(10);
        when(orderRepository.save(any(OrderEntity.class))).thenAnswer(invocation -> {
            OrderEntity order = invocation.getArgument(0);
            ReflectionTestUtils.setField(order, "id", generatedOrderId);
            return order;
        });

        OrderResponse response = orderService.placeOrder(request);

        assertThat(response.id()).isEqualTo(generatedOrderId);
        assertThat(response.status()).isEqualTo(OrderStatus.PENDING);
        verify(inventoryEventPublisher).publishReservation(generatedOrderId, 1L, 2, 0);
    }

    @Test
    void placeOrderFailsFastWhenVisibleStockIsInsufficient() {
        CreateOrderRequest request = new CreateOrderRequest("customer-1", 1L, 20);

        when(productRepository.existsById(1L)).thenReturn(true);
        when(stockCacheService.getStock(1L)).thenReturn(3);
        when(orderRepository.save(any(OrderEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        OrderResponse response = orderService.placeOrder(request);

        assertThat(response.status()).isEqualTo(OrderStatus.FAILED);
        assertThat(response.statusReason()).isEqualTo("Insufficient stock");
        verify(inventoryEventPublisher, never()).publishReservation(any(), any(), any(Integer.class), any(Integer.class));
    }
}
