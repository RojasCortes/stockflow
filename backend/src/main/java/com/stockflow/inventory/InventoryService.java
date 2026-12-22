package com.stockflow.inventory;

import com.stockflow.products.Product;
import com.stockflow.products.ProductRepository;
import com.stockflow.shared.web.ConflictException;
import com.stockflow.shared.web.InvalidFieldException;
import com.stockflow.shared.web.PageResponse;
import com.stockflow.users.User;
import com.stockflow.users.UserRepository;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** The only place that changes stock, so every change leaves a movement behind. */
@Service
public class InventoryService {

    private final StockMovementRepository movements;
    private final ProductRepository products;
    private final UserRepository users;

    public InventoryService(StockMovementRepository movements, ProductRepository products, UserRepository users) {
        this.movements = movements;
        this.products = products;
        this.users = users;
    }

    @Transactional(readOnly = true)
    public PageResponse<StockMovementResponse> search(Long productId, MovementType type, int page, int size) {
        return PageResponse.from(
                movements.search(productId, type, PageRequest.of(page, size, Sort.by("id").descending())),
                StockMovementResponse::from);
    }

    /** Records a movement entered by a person. */
    @Transactional
    public StockMovementResponse record(StockMovementRequest request, long userId) {
        Product product = lock(List.of(request.productId())).get(request.productId());
        if (product == null) {
            throw new InvalidFieldException("productId", "product.unknown");
        }
        int change = switch (request.type()) {
            case IN -> request.quantity();
            case OUT -> -request.quantity();
            case ADJUSTMENT -> request.quantity() - product.getStock();
        };
        if (change == 0) {
            throw new InvalidFieldException("quantity", request.type() == MovementType.ADJUSTMENT
                    ? "stock.already-matches" : "stock.zero-quantity");
        }
        if ((long) product.getStock() + change > Integer.MAX_VALUE) {
            throw new InvalidFieldException("quantity", "stock.too-large");
        }
        if (product.getStock() + change < 0) {
            throw new ConflictException("quantity", "stock.insufficient", product.getName(), product.getStock());
        }
        String note = request.note() == null || request.note().isBlank() ? null : request.note().strip();
        return StockMovementResponse.from(
                move(product, users.getReferenceById(userId), request.type(), change, null, note));
    }

    /**
     * Loads products and holds them until the transaction ends, so nobody else can take the same units.
     * Always in id order, so two sales sharing products wait for each other instead of deadlocking.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public Map<Long, Product> lock(Collection<Long> productIds) {
        return products.findAllForUpdate(productIds).stream()
                .collect(Collectors.toMap(Product::getId, Function.identity()));
    }

    /** Changes the stock of a product obtained from {@link #lock} and records the movement. */
    @Transactional(propagation = Propagation.MANDATORY)
    public StockMovement move(Product product, User user, MovementType type, int change, Long saleId, String note) {
        product.changeStock(change);
        return movements.save(new StockMovement(product, user, type, change, saleId, note));
    }
}
