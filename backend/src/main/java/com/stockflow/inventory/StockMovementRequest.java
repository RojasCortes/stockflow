package com.stockflow.inventory;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

public record StockMovementRequest(
        @NotNull Long productId,
        @NotNull MovementType type,
        @Schema(description = "IN and OUT: units moved. ADJUSTMENT: units actually counted, which become the stock.")
        @NotNull @PositiveOrZero Integer quantity,
        @Size(max = 200) String note) {
}
