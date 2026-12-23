package com.stockflow.dashboard;

import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.stockflow.ApiClient;
import com.stockflow.IntegrationTest;
import com.stockflow.auth.AuthenticatedUser;
import com.stockflow.users.Role;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

@IntegrationTest
@Transactional
class DashboardApiTest {

    private static final ZoneId ZONE = ZoneId.of("America/Bogota");

    @Autowired
    private ApiClient api;

    private AuthenticatedUser user;
    private LocalDate today;

    @BeforeEach
    void insertUser() {
        user = api.insertUser("Eva", Role.EMPLOYEE);
        today = LocalDate.now(ZONE);
    }

    @Test
    void groupsSalesByLocalDay() throws Exception {
        insertSale(today.minusDays(1), LocalTime.MIN, "10.00", "COMPLETED");
        // Already the next day in UTC.
        insertSale(today.minusDays(1), LocalTime.of(23, 59), "5.50", "COMPLETED");
        insertSale(today, LocalTime.MIN, "1.00", "COMPLETED");
        insertSale(today, LocalTime.MIN, "100.00", "CANCELLED");
        insertSale(today.minusDays(3), LocalTime.of(23, 59), "100.00", "COMPLETED");

        api.getAs(user, "/api/dashboard?days=3&zone=" + ZONE)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.salesByDay[*].date", contains(
                        today.minusDays(2).toString(), today.minusDays(1).toString(), today.toString())))
                .andExpect(jsonPath("$.salesByDay[*].sales", contains(0, 2, 1)))
                .andExpect(jsonPath("$.salesByDay[1].revenue").value(15.5))
                .andExpect(jsonPath("$.sales").value(3))
                .andExpect(jsonPath("$.revenue").value(16.5))
                .andExpect(jsonPath("$.recentSales.length()").value(5));
    }

    @Test
    void countsActiveAndLowStockProducts() throws Exception {
        api.insertProduct("A-1", "1.00", 10);
        api.insertProduct("A-2", "1.00", 2);
        api.insert("update products set active = false where id = ? returning id",
                api.insertProduct("A-3", "1.00", 0));

        api.getAs(user, "/api/dashboard")
                .andExpect(jsonPath("$.activeProducts").value(2))
                .andExpect(jsonPath("$.lowStockProducts").value(1))
                .andExpect(jsonPath("$.lowStock[*].sku", contains("A-2")))
                .andExpect(jsonPath("$.salesByDay.length()").value(30));
    }

    @Test
    void ranksWhatSoldAndComparesWithThePreviousPeriod() throws Exception {
        long hammer = api.insertProduct("A-1", "10.00", 50);
        long drill = api.insertProduct("A-2", "100.00", 50);
        sell(hammer, 5);
        sell(drill, 1);
        long cancelled = ApiClient.idOf(sell(drill, 9));
        api.insert("update sales set status = 'CANCELLED' where id = ? returning id", cancelled);
        // A later change of cost must not alter the profit of past sales.
        api.insert("update products set cost = 9 where id = ? returning id", hammer);
        insertSale(today.minusDays(7), LocalTime.MIN, "75.00", "COMPLETED");
        insertSale(today.minusDays(14), LocalTime.MIN, "500.00", "COMPLETED");

        api.getAs(user, "/api/dashboard?days=7&zone=" + ZONE)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.topProducts[*].name", contains("Product A-1", "Product A-2")))
                .andExpect(jsonPath("$.topProducts[*].units", contains(5, 1)))
                .andExpect(jsonPath("$.topProducts[1].revenue").value(100.0))
                .andExpect(jsonPath("$.topCategories.length()").value(1))
                .andExpect(jsonPath("$.topCategories[0].revenue").value(150.0))
                .andExpect(jsonPath("$.revenue").value(150.0))
                .andExpect(jsonPath("$.profit").value(144.0))
                .andExpect(jsonPath("$.previous.sales").value(1))
                .andExpect(jsonPath("$.previous.revenue").value(75.0));
    }

    @ParameterizedTest
    @ValueSource(strings = {"days=0", "days=91", "zone=Mars/Base", "zone=-05:00"})
    void rejectsInvalidPeriods(String query) throws Exception {
        api.getAs(user, "/api/dashboard?" + query).andExpect(status().isBadRequest());
    }

    private ResultActions sell(long product, int quantity) throws Exception {
        return api.postAs(user, "/api/sales",
                "{\"items\":[{\"productId\":%d,\"quantity\":%d}]}".formatted(product, quantity));
    }

    private void insertSale(LocalDate date, LocalTime time, String total, String status) {
        api.insert("insert into sales (user_id, total, status, created_at) values (?, ?, ?, ?) returning id",
                user.id(), new BigDecimal(total), status, Timestamp.from(date.atTime(time).atZone(ZONE).toInstant()));
    }
}
