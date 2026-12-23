package com.stockflow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

/** Rules the database must enforce even if application code has a bug. */
@IntegrationTest
@Transactional
class DatabaseSchemaTest {

    @Autowired
    private JdbcTemplate jdbc;

    private long userId;
    private long categoryId;
    private long productId;
    private long saleId;

    @BeforeEach
    void insertValidRows() {
        userId = insertUser("ana@example.com", "ADMIN");
        categoryId = insertCategory("Tools");
        productId = insertProduct("SKU-1", "10.50", "6.00", 5, 2);
        saleId = insertSale("21.00", "COMPLETED");
    }

    @Test
    void emailIsUniqueIgnoringCase() {
        assertViolates("uq_users_email", () -> insertUser("ANA@example.com", "EMPLOYEE"));
    }

    @Test
    void roleMustBeKnown() {
        assertViolates("ck_users_role", () -> insertUser("bob@example.com", "OWNER"));
    }

    @Test
    void categoryNameIsUniqueIgnoringCase() {
        assertViolates("uq_categories_name", () -> insertCategory("tools"));
    }

    @Test
    void customerDocumentIsUniqueButOptional() {
        insertCustomer(null);
        insertCustomer(null);
        insertCustomer("123");
        assertViolates("uq_customers_document", () -> insertCustomer("123"));
    }

    @Test
    void skuIsUniqueIgnoringCase() {
        assertViolates("uq_products_sku", () -> insertProduct("sku-1", "1.00", "1.00", 0, 0));
    }

    @ParameterizedTest
    @CsvSource({
            "ck_products_price,     -0.01, 1.00,  0,  0",
            "ck_products_cost,       1.00, -0.01, 0,  0",
            "ck_products_stock,      1.00, 1.00, -1,  0",
            "ck_products_min_stock,  1.00, 1.00,  0, -1",
    })
    void productAmountsCannotBeNegative(String constraint, String price, String cost, int stock, int minStock) {
        assertViolates(constraint, () -> insertProduct("SKU-2", price, cost, stock, minStock));
    }

    @Test
    void stockCannotBeReducedBelowZero() {
        assertViolates("ck_products_stock",
                () -> jdbc.update("update products set stock = stock - 6 where id = ?", productId));
    }

    @Test
    void categoryInUseCannotBeDeleted() {
        assertViolates("fk_products_category",
                () -> jdbc.update("delete from categories where id = ?", categoryId));
    }

    @Test
    void soldProductCannotBeDeleted() {
        insertSaleItem(2, "10.50", "21.00");
        assertViolates("fk_sale_items_product",
                () -> jdbc.update("delete from products where id = ?", productId));
    }

    @Test
    void saleStatusMustBeKnown() {
        assertViolates("ck_sales_status", () -> insertSale("1.00", "PENDING"));
    }

    @Test
    void saleTotalCannotBeNegative() {
        assertViolates("ck_sales_total", () -> insertSale("-0.01", "COMPLETED"));
    }

    @Test
    void saleItemKeepsPriceAfterProductPriceChanges() {
        insertSaleItem(2, "10.50", "21.00");
        jdbc.update("update products set price = 99.99 where id = ?", productId);

        BigDecimal unitPrice = jdbc.queryForObject(
                "select unit_price from sale_items where sale_id = ?", BigDecimal.class, saleId);
        assertThat(unitPrice).isEqualByComparingTo("10.50");
    }

    @ParameterizedTest
    @CsvSource({
            "ck_sale_items_quantity,    0, 10.50,  0.00",
            "ck_sale_items_unit_price,  1, -1.00, -1.00",
            "ck_sale_items_subtotal,    2, 10.50, 20.99",
    })
    void saleItemAmountsMustBeConsistent(String constraint, int quantity, String unitPrice, String subtotal) {
        assertViolates(constraint, () -> insertSaleItem(quantity, unitPrice, subtotal));
    }

    @Test
    void productAppearsOncePerSale() {
        insertSaleItem(1, "10.50", "10.50");
        assertViolates("uq_sale_items_sale_product", () -> insertSaleItem(1, "10.50", "10.50"));
    }

    @ParameterizedTest
    @CsvSource({"IN, 5", "OUT, -5", "ADJUSTMENT, 3", "ADJUSTMENT, -3"})
    void acceptsMovementsWhoseSignMatchesTheirType(String type, int quantity) {
        assertThat(insertMovement(type, quantity)).isEqualTo(1);
    }

    @ParameterizedTest
    @CsvSource({"IN, -5", "OUT, 5", "IN, 0", "OUT, 0", "ADJUSTMENT, 0"})
    void rejectsMovementsWhoseSignContradictsTheirType(String type, int quantity) {
        assertViolates("ck_stock_movements_quantity", () -> insertMovement(type, quantity));
    }

    @Test
    void movementTypeMustBeKnown() {
        assertViolates("ck_stock_movements_type", () -> insertMovement("TRANSFER", 1));
    }

    private static void assertViolates(String constraint, Runnable statement) {
        assertThatThrownBy(statement::run)
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("\"" + constraint + "\"");
    }

    private long insertUser(String email, String role) {
        return insert("insert into users (name, email, password_hash, role) values ('Ana', ?, 'hash', ?) returning id",
                email, role);
    }

    private long insertCategory(String name) {
        return insert("insert into categories (name) values (?) returning id", name);
    }

    private long insertCustomer(String document) {
        return insert("insert into customers (name, document) values ('Luis', ?) returning id", document);
    }

    private long insertProduct(String sku, String price, String cost, int stock, int minStock) {
        return insert("""
                insert into products (category_id, sku, name, price, cost, stock, min_stock)
                values (?, ?, 'Drill', ?, ?, ?, ?) returning id
                """, categoryId, sku, new BigDecimal(price), new BigDecimal(cost), stock, minStock);
    }

    private long insertSale(String total, String status) {
        return insert("insert into sales (user_id, total, status) values (?, ?, ?) returning id",
                userId, new BigDecimal(total), status);
    }

    private void insertSaleItem(int quantity, String unitPrice, String subtotal) {
        jdbc.update("""
                insert into sale_items (sale_id, product_id, quantity, unit_price, unit_cost, subtotal)
                values (?, ?, ?, ?, 1, ?)
                """, saleId, productId, quantity, new BigDecimal(unitPrice), new BigDecimal(subtotal));
    }

    private int insertMovement(String type, int quantity) {
        return jdbc.update("insert into stock_movements (product_id, user_id, type, quantity) values (?, ?, ?, ?)",
                productId, userId, type, quantity);
    }

    private long insert(String sql, Object... args) {
        return jdbc.queryForObject(sql, Long.class, args);
    }
}
