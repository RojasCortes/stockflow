package com.stockflow.products;

import com.stockflow.categories.CategoryResponse;
import java.math.BigDecimal;

public record ProductResponse(Long id, CategoryResponse category, String sku, String name, BigDecimal price,
        BigDecimal cost, int stock, int minStock, boolean active) {

    public static ProductResponse from(Product product) {
        return new ProductResponse(product.getId(), CategoryResponse.from(product.getCategory()), product.getSku(),
                product.getName(), product.getPrice(), product.getCost(), product.getStock(), product.getMinStock(),
                product.isActive());
    }
}
