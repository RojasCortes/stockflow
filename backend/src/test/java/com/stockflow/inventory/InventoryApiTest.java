package com.stockflow.inventory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.stockflow.ApiClient;
import com.stockflow.IntegrationTest;
import com.stockflow.auth.AuthenticatedUser;
import com.stockflow.users.Role;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

@IntegrationTest
@Transactional
class InventoryApiTest {

    @Autowired
    private ApiClient api;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private EntityManager entityManager;

    private AuthenticatedUser admin;
    private AuthenticatedUser employee;
    private long product;

    @BeforeEach
    void insertRows() {
        admin = api.insertUser("Ana", Role.ADMIN);
        employee = api.insertUser("Eva", Role.EMPLOYEE);
        product = api.insertProduct("DR-1", "10.00", 10);
    }

    @ParameterizedTest
    @CsvSource({"IN, 5, 5, 15", "OUT, 4, -4, 6", "OUT, 10, -10, 0", "ADJUSTMENT, 7, -3, 7", "ADJUSTMENT, 12, 2, 12"})
    void changesStockAndKeepsAMovement(String type, int quantity, int change, int stock) throws Exception {
        record(admin, type, quantity)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.quantity").value(change))
                .andExpect(jsonPath("$.note").value("Count"))
                .andExpect(jsonPath("$.userName").value("Ana"));

        assertThat(stock()).isEqualTo(stock);
        api.getAs(employee, "/api/stock-movements?productId=" + product)
                .andExpect(jsonPath("$.totalItems").value(1))
                .andExpect(jsonPath("$.items[0].sku").value("DR-1"));
    }

    @Test
    void cannotTakeMoreThanThereIs() throws Exception {
        record(employee, "OUT", 11)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errors.quantity").value("Product DR-1: only 10 in stock"));
        assertThat(stock()).isEqualTo(10);
    }

    @ParameterizedTest
    @CsvSource({"IN, 0", "OUT, 0", "ADJUSTMENT, 10", "IN, -1", "IN, 2147483647"})
    void rejectsMovementsThatMakeNoSense(String type, int quantity) throws Exception {
        record(admin, type, quantity)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.quantity").exists());
        assertThat(stock()).isEqualTo(10);
    }

    @Test
    void rejectsUnknownProductAndMissingFields() throws Exception {
        api.postAs(admin, "/api/stock-movements", "{\"productId\": 999999, \"type\": \"IN\", \"quantity\": 1}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.productId").exists());
        api.postAs(admin, "/api/stock-movements", "{}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.length()").value(3));
        api.postAs(employee, "/api/stock-movements", "{}").andExpect(status().isBadRequest());
    }

    @Test
    void onlyAdministratorsAdjust() throws Exception {
        record(employee, "ADJUSTMENT", 3).andExpect(status().isForbidden());
        record(employee, "IN", 3).andExpect(status().isCreated());
        assertThat(stock()).isEqualTo(13);
    }

    @Test
    void listsNewestFirstAndFiltersByType() throws Exception {
        record(admin, "IN", 1);
        record(admin, "OUT", 2);
        record(admin, "IN", 3);

        api.getAs(admin, "/api/stock-movements").andExpect(jsonPath("$.items[*].quantity", contains(3, -2, 1)));
        api.getAs(admin, "/api/stock-movements?type=IN").andExpect(jsonPath("$.items[*].quantity", contains(3, 1)));
        api.getAs(admin, "/api/stock-movements?type=GIFT").andExpect(status().isBadRequest());
    }

    @Test
    void lowStockFilterFindsProductsAtOrBelowTheirMinimum() throws Exception {
        api.insertProduct("LOW-1", "1.00", 2);
        api.insertProduct("OK-1", "1.00", 3);

        api.getAs(employee, "/api/products?lowStock=true").andExpect(jsonPath("$.items[*].sku", contains("LOW-1")));
    }

    private ResultActions record(AuthenticatedUser user, String type, int quantity) throws Exception {
        return api.postAs(user, "/api/stock-movements", """
                {"productId": %d, "type": "%s", "quantity": %d, "note": " Count "}
                """.formatted(product, type, quantity));
    }

    private int stock() {
        entityManager.flush();
        return jdbc.queryForObject("select stock from products where id = ?", Integer.class, product);
    }
}
