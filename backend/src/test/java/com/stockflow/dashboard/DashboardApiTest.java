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

    @ParameterizedTest
    @ValueSource(strings = {"days=0", "days=91", "zone=Mars/Base", "zone=-05:00"})
    void rejectsInvalidPeriods(String query) throws Exception {
        api.getAs(user, "/api/dashboard?" + query).andExpect(status().isBadRequest());
    }

    private void insertSale(LocalDate date, LocalTime time, String total, String status) {
        api.insert("insert into sales (user_id, total, status, created_at) values (?, ?, ?, ?) returning id",
                user.id(), new BigDecimal(total), status, Timestamp.from(date.atTime(time).atZone(ZONE).toInstant()));
    }
}
