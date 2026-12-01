package com.sentinelops.inventory.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface StockItemRepository extends JpaRepository<StockItem, String> {

    @Modifying(flushAutomatically = true)
    @Query("""
            update StockItem item
            set item.available = item.available - :quantity,
                item.reserved = item.reserved + :quantity
            where item.sku = :sku and item.available >= :quantity
            """)
    int reserve(@Param("sku") String sku, @Param("quantity") int quantity);

    @Modifying(flushAutomatically = true)
    @Query("""
            update StockItem item
            set item.available = item.available + :quantity,
                item.reserved = item.reserved - :quantity
            where item.sku = :sku and item.reserved >= :quantity
            """)
    int release(@Param("sku") String sku, @Param("quantity") int quantity);
}
