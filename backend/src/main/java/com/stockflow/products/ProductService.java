package com.stockflow.products;

import com.stockflow.categories.Category;
import com.stockflow.categories.CategoryRepository;
import com.stockflow.shared.web.ConflictException;
import com.stockflow.shared.web.InvalidFieldException;
import com.stockflow.shared.web.NotFoundException;
import com.stockflow.shared.web.PageResponse;
import java.util.Locale;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProductService {

    // The id breaks ties, so a product never repeats or goes missing between pages.
    private static final Sort BY_NAME = Sort.by(Sort.Order.asc("name").ignoreCase(), Sort.Order.asc("id"));

    private final ProductRepository products;
    private final CategoryRepository categories;

    public ProductService(ProductRepository products, CategoryRepository categories) {
        this.products = products;
        this.categories = categories;
    }

    @Transactional(readOnly = true)
    public PageResponse<ProductResponse> search(ProductFilter filter, int page, int size) {
        return PageResponse.from(
                products.findAll(filter.toSpecification(), PageRequest.of(page, size, BY_NAME)),
                ProductResponse::from);
    }

    @Transactional(readOnly = true)
    public ProductResponse get(long id) {
        return ProductResponse.from(find(id));
    }

    @Transactional
    public ProductResponse create(ProductRequest request) {
        String sku = availableSku(request.sku(), null);
        Product product = new Product(category(request.categoryId()), sku, request.name().strip(),
                request.price(), request.cost(), request.minStock());
        return ProductResponse.from(products.save(product));
    }

    @Transactional
    public ProductResponse update(long id, ProductRequest request) {
        Product product = find(id);
        String sku = availableSku(request.sku(), id);
        product.updateDetails(category(request.categoryId()), sku, request.name().strip(),
                request.price(), request.cost(), request.minStock());
        return ProductResponse.from(product);
    }

    @Transactional
    public void setActive(long id, boolean active) {
        find(id).setActive(active);
    }

    private Product find(long id) {
        return products.findById(id).orElseThrow(() -> new NotFoundException("product.not-found"));
    }

    private Category category(long id) {
        return categories.findById(id)
                .orElseThrow(() -> new InvalidFieldException("categoryId", "category.unknown"));
    }

    private String availableSku(String requested, Long ownId) {
        String sku = requested.strip().toUpperCase(Locale.ROOT);
        products.findBySku(sku).filter(other -> !other.getId().equals(ownId)).ifPresent(other -> {
            throw new ConflictException("sku", "product.duplicate-sku");
        });
        return sku;
    }
}
