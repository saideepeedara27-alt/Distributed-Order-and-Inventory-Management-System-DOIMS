package com.doims.repository;

import com.doims.entity.Product;
import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProductRepository extends JpaRepository<Product, Long> {

    Optional<Product> findBySku(String sku);

    boolean existsBySku(String sku);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
        update Product p
           set p.stock = p.stock - :quantity,
               p.updatedAt = :updatedAt
         where p.id = :productId
           and p.stock >= :quantity
        """)
    int reserveStock(
        @Param("productId") Long productId,
        @Param("quantity") int quantity,
        @Param("updatedAt") Instant updatedAt
    );

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
        update Product p
           set p.stock = p.stock + :quantity,
               p.updatedAt = :updatedAt
         where p.id = :productId
        """)
    int releaseStock(
        @Param("productId") Long productId,
        @Param("quantity") int quantity,
        @Param("updatedAt") Instant updatedAt
    );

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
        update Product p
           set p.stock = p.stock + :delta,
               p.updatedAt = :updatedAt
         where p.id = :productId
           and p.stock + :delta >= 0
        """)
    int adjustStock(
        @Param("productId") Long productId,
        @Param("delta") int delta,
        @Param("updatedAt") Instant updatedAt
    );
}
