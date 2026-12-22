package com.stockflow.demo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.stockflow.ApiClient;
import com.stockflow.IntegrationTest;
import com.stockflow.users.Role;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.annotation.Transactional;

@IntegrationTest
@TestPropertySource(properties = {
        "stockflow.demo.enabled=true",
        "stockflow.demo.email=demo@stockflow.test",
        "stockflow.demo.password=demo-test-password",
})
@Transactional
class DemoDataTest {

    @Autowired
    private DemoData demoData;

    @Autowired
    private ApiClient api;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void sampleDataIsConsistent() {
        assertThat(count("sales where status = 'COMPLETED'")).isGreaterThan(100);
        assertThat(count("sales where status = 'CANCELLED'")).isPositive();
        assertThat(count("products where stock <= min_stock")).isPositive();
        assertThat(count("sales where created_at > now()")).isZero();
        assertThat(count("""
                products p where stock <> (select sum(quantity) from stock_movements m where m.product_id = p.id)
                """)).isZero();
        assertThat(count("""
                sales s where total is distinct from (select sum(subtotal) from sale_items i where i.sale_id = s.id)
                """)).isZero();
    }

    @Test
    void restartUndoesWhatVisitorsChanged() {
        long products = count("products");
        jdbc.update("update products set name = 'Changed'");
        api.insertProduct("EXTRA", "1.00", 1);
        jdbc.update("update users set active = false where email = 'demo@stockflow.test'");

        demoData.run(null);

        assertThat(count("products")).isEqualTo(products);
        assertThat(count("products where name = 'Changed'")).isZero();
        assertThat(count("users where email = 'demo@stockflow.test' and active")).isEqualTo(1);
    }

    @Test
    void neverDeletesDataItDidNotCreate() {
        jdbc.update("delete from demo_data");
        long products = count("products");

        assertThatThrownBy(() -> demoData.run(null)).isInstanceOf(IllegalStateException.class);
        assertThat(count("products")).isEqualTo(products);
    }

    @Test
    void userAccountsAreReadOnly() throws Exception {
        var admin = api.insertUser("Ana", Role.ADMIN);
        api.getAs(admin, "/api/users").andExpect(status().isOk());
        api.postAs(admin, "/api/users", """
                {"name": "X", "email": "x@stockflow.test", "password": "long-enough-password", "role": "ADMIN"}
                """).andExpect(status().isForbidden());
        api.putAs(admin, "/api/users/" + admin.id(), "{\"name\": \"X\", \"role\": \"ADMIN\", \"active\": true}")
                .andExpect(status().isForbidden());
    }

    private long count(String from) {
        return jdbc.queryForObject("select count(*) from " + from, Long.class);
    }
}
