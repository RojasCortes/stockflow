package com.stockflow.products;

import com.stockflow.categories.Category;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import org.hibernate.annotations.DynamicUpdate;

/**
 * Updates write only the changed columns. Otherwise, editing a product's details would also
 * write back the stock it had when loaded and undo a sale made in the meantime.
 */
@Entity
@Table(name = "products")
@DynamicUpdate
public class Product {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id")
    private Category category;

    @Column(nullable = false)
    private String sku;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal price;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal cost;

    /** Starts at zero and changes only through inventory movements. */
    @Column(nullable = false)
    private int stock;

    @Column(nullable = false)
    private int minStock;

    @Column(nullable = false)
    private boolean active = true;

    protected Product() {
        // Required by JPA
    }

    public Product(Category category, String sku, String name, BigDecimal price, BigDecimal cost, int minStock) {
        updateDetails(category, sku, name, price, cost, minStock);
    }

    public final void updateDetails(Category category, String sku, String name, BigDecimal price, BigDecimal cost,
            int minStock) {
        this.category = category;
        this.sku = sku;
        this.name = name;
        this.price = price;
        this.cost = cost;
        this.minStock = minStock;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    /** Only InventoryService calls this, on a locked row, so that each change has its movement. */
    public void changeStock(int change) {
        int result = Math.addExact(stock, change);
        if (result < 0) {
            throw new IllegalStateException("Stock cannot go below zero");
        }
        stock = result;
    }

    public Long getId() {
        return id;
    }

    public Category getCategory() {
        return category;
    }

    public String getSku() {
        return sku;
    }

    public String getName() {
        return name;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public BigDecimal getCost() {
        return cost;
    }

    public int getStock() {
        return stock;
    }

    public int getMinStock() {
        return minStock;
    }

    public boolean isActive() {
        return active;
    }
}
