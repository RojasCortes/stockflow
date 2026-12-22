package com.stockflow.sales;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/** A sale with its products. {@code customerName} is null for a walk-in sale. */
public record SaleResponse(Long id, Long customerId, String customerName, String userName, BigDecimal total,
        SaleStatus status, Instant createdAt, List<Item> items) {

    public record Item(Long productId, String sku, String productName, int quantity, BigDecimal unitPrice,
            BigDecimal subtotal) {
    }

    static SaleResponse from(Sale sale) {
        SaleSummary summary = SaleSummary.from(sale);
        List<Item> items = sale.getItems().stream()
                .map(item -> new Item(item.getProduct().getId(), item.getProduct().getSku(),
                        item.getProduct().getName(), item.getQuantity(), item.getUnitPrice(), item.getSubtotal()))
                .toList();
        return new SaleResponse(summary.id(), summary.customerId(), summary.customerName(), summary.userName(),
                summary.total(), summary.status(), summary.createdAt(), items);
    }
}
