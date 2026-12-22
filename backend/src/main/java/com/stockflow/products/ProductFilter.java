package com.stockflow.products;

import com.stockflow.shared.web.LikePattern;
import jakarta.persistence.criteria.Predicate;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.jpa.domain.Specification;

/** Optional search criteria; a null value does not filter. */
public record ProductFilter(String search, Long categoryId, Boolean active, boolean lowStock) {

    Specification<Product> toSpecification() {
        return (product, query, criteria) -> {
            List<Predicate> conditions = new ArrayList<>();
            if (search != null && !search.isBlank()) {
                String pattern = LikePattern.contains(search);
                conditions.add(criteria.or(
                        criteria.like(criteria.lower(product.get("name")), pattern, LikePattern.ESCAPE),
                        criteria.like(criteria.lower(product.get("sku")), pattern, LikePattern.ESCAPE)));
            }
            if (categoryId != null) {
                conditions.add(criteria.equal(product.get("category").get("id"), categoryId));
            }
            if (active != null) {
                conditions.add(criteria.equal(product.get("active"), active));
            }
            if (lowStock) {
                conditions.add(criteria.le(product.<Integer>get("stock"), product.<Integer>get("minStock")));
            }
            return criteria.and(conditions.toArray(Predicate[]::new));
        };
    }
}
