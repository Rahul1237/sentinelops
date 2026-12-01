package com.sentinelops.order.persistence;

import com.sentinelops.order.domain.OrderLineDraft;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "order_lines")
public class OrderLine {

    @Id
    private UUID id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "order_id", nullable = false)
    private CustomerOrder customerOrder;

    @Column(nullable = false, length = 64)
    private String sku;

    @Column(nullable = false)
    private int quantity;

    @Column(name = "unit_amount", nullable = false, precision = 19, scale = 2)
    private BigDecimal unitAmount;

    protected OrderLine() {
    }

    static OrderLine of(CustomerOrder order, OrderLineDraft draft) {
        OrderLine line = new OrderLine();
        line.id = UUID.randomUUID();
        line.customerOrder = order;
        line.sku = draft.sku();
        line.quantity = draft.quantity();
        line.unitAmount = draft.unitAmount();
        return line;
    }

    public String getSku() {
        return sku;
    }

    public int getQuantity() {
        return quantity;
    }

    public BigDecimal getUnitAmount() {
        return unitAmount;
    }
}
