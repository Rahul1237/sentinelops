package com.sentinelops.order.domain;

import java.math.BigDecimal;

public record OrderLineDraft(String sku, int quantity, BigDecimal unitAmount) {
}
