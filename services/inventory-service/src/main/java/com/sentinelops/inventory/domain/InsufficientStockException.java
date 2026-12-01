package com.sentinelops.inventory.domain;

public class InsufficientStockException extends RuntimeException {

    public InsufficientStockException(String sku) {
        super("Not enough available units for " + sku);
    }
}
