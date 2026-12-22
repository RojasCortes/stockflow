package com.stockflow.inventory;

import com.stockflow.products.Product;
import com.stockflow.users.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;

/** One change in a product's stock. Movements are never edited or deleted. */
@Entity
@Table(name = "stock_movements")
public class StockMovement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id")
    private Product product;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id")
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private MovementType type;

    /** Signed: positive adds units, negative removes them. */
    @Column(nullable = false)
    private int quantity;

    /** Sale that caused it; null for manual movements. */
    @Column(name = "reference_id")
    private Long saleId;

    private String note;

    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    protected StockMovement() {
        // Required by JPA
    }

    StockMovement(Product product, User user, MovementType type, int quantity, Long saleId, String note) {
        this.product = product;
        this.user = user;
        this.type = type;
        this.quantity = quantity;
        this.saleId = saleId;
        this.note = note;
    }

    public Long getId() {
        return id;
    }

    public Product getProduct() {
        return product;
    }

    public User getUser() {
        return user;
    }

    public MovementType getType() {
        return type;
    }

    public int getQuantity() {
        return quantity;
    }

    public Long getSaleId() {
        return saleId;
    }

    public String getNote() {
        return note;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
