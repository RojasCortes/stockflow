package com.stockflow.sales;

import static org.assertj.core.api.Assertions.assertThat;

import com.stockflow.ApiClient;
import com.stockflow.IntegrationTest;
import com.stockflow.shared.web.ConflictException;
import com.stockflow.users.Role;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

/** Real parallel transactions, so nothing here can be rolled back: the rows are deleted afterwards. */
@IntegrationTest
class SaleConcurrencyTest {

    private static final int THREADS = 8;

    @Autowired
    private SaleService sales;

    @Autowired
    private ApiClient api;

    @Autowired
    private JdbcTemplate jdbc;

    private long user;
    private long first;
    private long second;

    @BeforeEach
    void insertRows() {
        user = api.insertUser("Parallel", Role.ADMIN).id();
        first = api.insertProduct("P-1", "1.00", 5);
        second = api.insertProduct("P-2", "1.00", 5);
    }

    @AfterEach
    void deleteRows() {
        jdbc.execute("truncate stock_movements, sale_items, sales, products, categories");
        jdbc.update("delete from users where id = ?", user);
    }

    @Test
    void neverSellsTheSameUnitTwice() throws Exception {
        // Opposite orders would deadlock if products were not always locked in the same one.
        int sold = succeeded(i -> () -> sales.create(new SaleRequest(null, i % 2 == 0
                ? List.of(new SaleRequest.Item(first, 1), new SaleRequest.Item(second, 1))
                : List.of(new SaleRequest.Item(second, 1), new SaleRequest.Item(first, 1))), user));

        assertThat(sold).isEqualTo(5);
        assertThat(stock(first)).isZero();
        assertThat(stock(second)).isZero();
    }

    @Test
    void cancelsOnlyOnce() throws Exception {
        long sale = sales.create(new SaleRequest(null, List.of(new SaleRequest.Item(first, 2))), user).id();

        int cancelled = succeeded(i -> () -> sales.cancel(sale, user));

        assertThat(cancelled).isEqualTo(1);
        assertThat(stock(first)).isEqualTo(5);
    }

    @Test
    void cancellingAndSellingTogetherLosesNoUnits() throws Exception {
        List<Long> existing = new ArrayList<>();
        for (int i = 0; i < THREADS / 2; i++) {
            existing.add(sales.create(new SaleRequest(null, List.of(new SaleRequest.Item(first, 1))), user).id());
        }

        // One unit is left and four come back while four are sold.
        succeeded(i -> () -> i % 2 == 0
                ? sales.cancel(existing.get(i / 2), user)
                : sales.create(new SaleRequest(null, List.of(new SaleRequest.Item(first, 1))), user));

        int moved = jdbc.queryForObject(
                "select sum(quantity) from stock_movements where product_id = ?", Integer.class, first);
        assertThat(stock(first)).isEqualTo(5 + moved);
    }

    private interface Task {
        Callable<?> number(int i);
    }

    /** Starts every task at once. Returns how many succeeded; the rest must fail with a conflict. */
    private int succeeded(Task task) throws Exception {
        CountDownLatch start = new CountDownLatch(1);
        List<Future<?>> results = new ArrayList<>();
        try (ExecutorService executor = Executors.newFixedThreadPool(THREADS)) {
            for (int i = 0; i < THREADS; i++) {
                Callable<?> call = task.number(i);
                results.add(executor.submit(() -> {
                    start.await();
                    try {
                        call.call();
                        return true;
                    } catch (ConflictException e) {
                        return false;
                    }
                }));
            }
            start.countDown();
        }
        int count = 0;
        for (Future<?> result : results) {
            count += Boolean.TRUE.equals(result.get()) ? 1 : 0;
        }
        return count;
    }

    private int stock(long product) {
        return jdbc.queryForObject("select stock from products where id = ?", Integer.class, product);
    }
}
