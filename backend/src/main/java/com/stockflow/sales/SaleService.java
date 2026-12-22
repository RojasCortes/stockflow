package com.stockflow.sales;

import com.stockflow.customers.Customer;
import com.stockflow.customers.CustomerRepository;
import com.stockflow.inventory.InventoryService;
import com.stockflow.inventory.MovementType;
import com.stockflow.products.Product;
import com.stockflow.shared.web.ConflictException;
import com.stockflow.shared.web.InvalidFieldException;
import com.stockflow.shared.web.NotFoundException;
import com.stockflow.shared.web.PageResponse;
import com.stockflow.users.User;
import com.stockflow.users.UserRepository;
import java.math.BigDecimal;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SaleService {

    /** Largest value of sales.total, NUMERIC(14, 2). */
    private static final BigDecimal MAX_TOTAL = new BigDecimal("999999999999.99");

    private final SaleRepository sales;
    private final CustomerRepository customers;
    private final UserRepository users;
    private final InventoryService inventory;

    public SaleService(SaleRepository sales, CustomerRepository customers, UserRepository users,
            InventoryService inventory) {
        this.sales = sales;
        this.customers = customers;
        this.users = users;
        this.inventory = inventory;
    }

    @Transactional(readOnly = true)
    public PageResponse<SaleSummary> search(Long customerId, SaleStatus status, int page, int size) {
        return PageResponse.from(
                sales.search(customerId, status, PageRequest.of(page, size, Sort.by("id").descending())),
                SaleSummary::from);
    }

    @Transactional(readOnly = true)
    public SaleResponse get(long id) {
        return SaleResponse.from(sales.findWithItems(id).orElseThrow(SaleService::notFound));
    }

    /** Saves the sale and takes its units out of stock, or does neither. */
    @Transactional
    public SaleResponse create(SaleRequest request, long userId) {
        List<SaleRequest.Item> items = request.items();
        rejectRepeatedProducts(items);
        User user = users.getReferenceById(userId);
        Sale sale = new Sale(customer(request.customerId()), user);

        Map<Long, Product> products = inventory.lock(items.stream().map(SaleRequest.Item::productId).toList());
        for (int i = 0; i < items.size(); i++) {
            SaleRequest.Item item = items.get(i);
            Product product = products.get(item.productId());
            if (product == null || !product.isActive()) {
                throw new InvalidFieldException("items[" + i + "].productId", "product.unavailable");
            }
            if (product.getStock() < item.quantity()) {
                throw new ConflictException("items[" + i + "].quantity", "stock.insufficient",
                        product.getName(), product.getStock());
            }
            sale.add(product, item.quantity());
        }
        if (sale.getTotal().compareTo(MAX_TOTAL) > 0) {
            throw new InvalidFieldException("items", "sale.total-too-large");
        }

        sales.save(sale);
        for (SaleItem item : sale.getItems()) {
            inventory.move(item.getProduct(), user, MovementType.OUT, -item.getQuantity(), sale.getId(), null);
        }
        return SaleResponse.from(sale);
    }

    /** Cancels the sale and puts its units back in stock. */
    @Transactional
    public SaleResponse cancel(long id, long userId) {
        Sale sale = sales.findForUpdate(id).orElseThrow(SaleService::notFound);
        if (sale.getStatus() == SaleStatus.CANCELLED) {
            throw new ConflictException("status", "sale.already-cancelled");
        }
        sale.cancel();
        User user = users.getReferenceById(userId);
        inventory.lock(sale.getItems().stream().map(item -> item.getProduct().getId()).toList());
        for (SaleItem item : sale.getItems()) {
            inventory.move(item.getProduct(), user, MovementType.IN, item.getQuantity(), sale.getId(), null);
        }
        return SaleResponse.from(sale);
    }

    private Customer customer(Long id) {
        if (id == null) {
            return null;
        }
        return customers.findById(id)
                .orElseThrow(() -> new InvalidFieldException("customerId", "customer.unknown"));
    }

    private static void rejectRepeatedProducts(List<SaleRequest.Item> items) {
        Set<Long> seen = new HashSet<>();
        for (int i = 0; i < items.size(); i++) {
            if (!seen.add(items.get(i).productId())) {
                throw new InvalidFieldException("items[" + i + "].productId", "sale.repeated-product");
            }
        }
    }

    private static NotFoundException notFound() {
        return new NotFoundException("sale.not-found");
    }
}
