package com.stockflow.dashboard;

import com.stockflow.inventory.InventoryService;
import com.stockflow.products.ProductFilter;
import com.stockflow.products.ProductResponse;
import com.stockflow.products.ProductService;
import com.stockflow.sales.SaleService;
import com.stockflow.shared.web.PageResponse;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class DashboardService {

    private static final int LIST_SIZE = 5;

    private final JdbcClient jdbc;
    private final ProductService products;
    private final SaleService sales;
    private final InventoryService inventory;

    DashboardService(JdbcClient jdbc, ProductService products, SaleService sales, InventoryService inventory) {
        this.jdbc = jdbc;
        this.products = products;
        this.sales = sales;
        this.inventory = inventory;
    }

    /** @param days days to cover, counting today in the given time zone */
    @Transactional(readOnly = true)
    public DashboardResponse get(int days, ZoneId zone) {
        List<DashboardResponse.Day> salesByDay = salesByDay(LocalDate.now(zone).minusDays(days - 1L), days, zone);
        PageResponse<ProductResponse> lowStock =
                products.search(new ProductFilter(null, null, true, true), 0, LIST_SIZE);
        return new DashboardResponse(
                products.search(new ProductFilter(null, null, true, false), 0, 1).totalItems(),
                lowStock.totalItems(),
                salesByDay.stream().mapToLong(DashboardResponse.Day::sales).sum(),
                salesByDay.stream().map(DashboardResponse.Day::revenue).reduce(BigDecimal.ZERO, BigDecimal::add),
                salesByDay,
                lowStock.items(),
                sales.search(null, null, 0, LIST_SIZE).items(),
                inventory.search(null, null, 0, LIST_SIZE).items());
    }

    private List<DashboardResponse.Day> salesByDay(LocalDate from, int days, ZoneId zone) {
        // Each day runs from its own local midnight to the next, so clock changes are handled.
        return jdbc.sql("""
                select day::date as date, count(s.id) as sales, coalesce(sum(s.total), 0) as revenue
                from generate_series(cast(:from as date), cast(:to as date), interval '1 day') as day
                left join sales s
                  on s.status = 'COMPLETED'
                 and s.created_at >= day::date::timestamp at time zone :zone
                 and s.created_at < (day::date + 1)::timestamp at time zone :zone
                group by day
                order by day
                """)
                .param("from", from)
                .param("to", from.plusDays(days - 1L))
                .param("zone", zone.getId())
                .query(DashboardResponse.Day.class)
                .list();
    }
}
