package com.stockflow.sales;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.List;

/** @param customerId null for a walk-in sale */
public record SaleRequest(Long customerId, @NotEmpty @Size(max = 100) List<@NotNull @Valid Item> items) {

    /** The price is not accepted from the client; the sale uses the product's current one. */
    public record Item(@NotNull Long productId, @NotNull @Positive Integer quantity) {
    }
}
