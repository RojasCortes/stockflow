package com.stockflow.sales;

import java.math.BigDecimal;
import java.time.Instant;

/** @param customerName null for a walk-in sale */
public record SaleSummary(Long id, Long customerId, String customerName, String userName, BigDecimal total,
        SaleStatus status, Instant createdAt) {

    static SaleSummary from(Sale sale) {
        boolean walkIn = sale.getCustomer() == null;
        return new SaleSummary(sale.getId(), walkIn ? null : sale.getCustomer().getId(),
                walkIn ? null : sale.getCustomer().getName(), sale.getUser().getName(), sale.getTotal(),
                sale.getStatus(), sale.getCreatedAt());
    }
}
