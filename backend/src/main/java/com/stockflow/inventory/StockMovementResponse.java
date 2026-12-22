package com.stockflow.inventory;

import java.time.Instant;

/** @param quantity signed change in stock */
public record StockMovementResponse(Long id, Long productId, String sku, String productName, MovementType type,
        int quantity, Long saleId, String note, String userName, Instant createdAt) {

    static StockMovementResponse from(StockMovement movement) {
        return new StockMovementResponse(movement.getId(), movement.getProduct().getId(),
                movement.getProduct().getSku(), movement.getProduct().getName(), movement.getType(),
                movement.getQuantity(), movement.getSaleId(), movement.getNote(), movement.getUser().getName(),
                movement.getCreatedAt());
    }
}
