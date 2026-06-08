package com.doims.repository;

import com.doims.entity.OrderEntity;
import com.doims.entity.OrderStatus;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OrderRepository extends JpaRepository<OrderEntity, UUID> {

    long countByStatus(OrderStatus status);

    List<OrderEntity> findTop25ByOrderByCreatedAtDesc();
}
