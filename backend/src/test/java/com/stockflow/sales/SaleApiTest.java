package com.stockflow.sales;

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
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

@IntegrationTest
@Transactional
class SaleApiTest {

    @Autowired
    private ApiClient api;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private EntityManager entityManager;

    private AuthenticatedUser admin;
    private AuthenticatedUser employee;
    private long customer;
    private long drill;
    private long hammer;

    @BeforeEach
    void insertRows() {
        admin = api.insertUser("Ana", Role.ADMIN);
        employee = api.insertUser("Eva", Role.EMPLOYEE);
        customer = api.insert("insert into customers (name) values ('Luis') returning id");
        drill = api.insertProduct("DR-1", "19.99", 10);
        hammer = api.insertProduct("HM-1", "5.50", 4);
    }

    @Test
    void calculatesTotalsAndTakesStock() throws Exception {
        long id = ApiClient.idOf(sell(customer, item(drill, 3), item(hammer, 4))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.items[*].subtotal", contains(59.97, 22.00)))
                .andExpect(jsonPath("$.total").value(81.97))
                .andExpect(jsonPath("$.customerName").value("Luis"))
                .andExpect(jsonPath("$.userName").value("Eva"))
                .andExpect(jsonPath("$.status").value("COMPLETED")));

        assertThat(stock(drill)).isEqualTo(7);
        assertThat(stock(hammer)).isZero();
        api.getAs(employee, "/api/stock-movements")
                .andExpect(jsonPath("$.items[*].quantity", contains(-4, -3)))
                .andExpect(jsonPath("$.items[0].saleId").value(id));
        api.getAs(employee, "/api/sales/" + id).andExpect(jsonPath("$.items.length()").value(2));
    }

    @Test
    void keepsThePriceOfTheDay() throws Exception {
        long id = ApiClient.idOf(sell(null, item(drill, 1)));
        entityManager.flush();
        jdbc.update("update products set price = 99 where id = ?", drill);
        entityManager.clear();

        api.getAs(employee, "/api/sales/" + id)
                .andExpect(jsonPath("$.items[0].unitPrice").value(19.99))
                .andExpect(jsonPath("$.total").value(19.99))
                .andExpect(jsonPath("$.customerName").isEmpty());
    }

    @Test
    void refusesToSellMoreThanThereIs() throws Exception {
        sell(null, item(drill, 1), item(hammer, 5))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errors['items[1].quantity']").value("Product HM-1: only 4 in stock"));

        assertThat(stock(drill)).isEqualTo(10);
        api.getAs(employee, "/api/sales").andExpect(jsonPath("$.totalItems").value(0));
    }

    @Test
    void rejectsInvalidSales() throws Exception {
        sell(null).andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.items").exists());
        sell(null, item(drill, 0)).andExpect(status().isBadRequest());
        sell(null, "null").andExpect(status().isBadRequest());
        sell(null, item(drill, 1), item(drill, 1)).andExpect(status().isBadRequest());
        sell(null, item(999_999, 1)).andExpect(status().isBadRequest());
        sell(999_999L, item(drill, 1))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.customerId").exists());
        jdbc.update("update products set active = false where id = ?", drill);
        sell(null, item(drill, 1)).andExpect(status().isBadRequest());
    }

    @Test
    void rejectsATotalThatDoesNotFit() throws Exception {
        long gold = api.insertProduct("AU-1", "9999999999.99", 1000);
        sell(null, item(gold, 1000))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.items").exists());
    }

    @Test
    void cancellingRestoresStockOnce() throws Exception {
        long id = ApiClient.idOf(sell(customer, item(drill, 3), item(hammer, 1)));

        cancel(employee, id).andExpect(status().isForbidden());
        assertThat(stock(drill)).isEqualTo(7);

        cancel(admin, id).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CANCELLED"));
        assertThat(stock(drill)).isEqualTo(10);
        assertThat(stock(hammer)).isEqualTo(4);

        cancel(admin, id).andExpect(status().isConflict());
        assertThat(stock(drill)).isEqualTo(10);
        api.getAs(admin, "/api/stock-movements?type=IN").andExpect(jsonPath("$.totalItems").value(2));
        cancel(admin, 999_999).andExpect(status().isNotFound());
    }

    @Test
    void filtersByCustomerAndStatus() throws Exception {
        sell(customer, item(drill, 1));
        long walkIn = ApiClient.idOf(sell(null, item(drill, 2)));
        cancel(admin, walkIn);

        api.getAs(employee, "/api/sales").andExpect(jsonPath("$.items[*].total", contains(39.98, 19.99)));
        api.getAs(employee, "/api/sales?customerId=" + customer)
                .andExpect(jsonPath("$.items[*].customerName", contains("Luis")));
        api.getAs(employee, "/api/sales?status=CANCELLED").andExpect(jsonPath("$.totalItems").value(1));
        api.getAs(employee, "/api/sales/999999").andExpect(status().isNotFound());
    }

    private ResultActions sell(Long customerId, String... items) throws Exception {
        return api.postAs(employee, "/api/sales",
                "{\"customerId\": %s, \"items\": [%s]}".formatted(customerId, String.join(",", items)));
    }

    private ResultActions cancel(AuthenticatedUser user, long id) throws Exception {
        return api.postAs(user, "/api/sales/" + id + "/cancel", "");
    }

    private static String item(long productId, int quantity) {
        return "{\"productId\": %d, \"quantity\": %d}".formatted(productId, quantity);
    }

    private int stock(long product) {
        entityManager.flush();
        return jdbc.queryForObject("select stock from products where id = ?", Integer.class, product);
    }
}
