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
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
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
        ZonedDateTime now = ZonedDateTime.now(zone);
        LocalDate from = now.toLocalDate().minusDays(days - 1L);
        ZonedDateTime start = from.atStartOfDay(zone);
        ZonedDateTime end = now.plus(1, ChronoUnit.SECONDS);
        List<DashboardResponse.Day> salesByDay = salesByDay(from, days, zone);
        PageResponse<ProductResponse> lowStock =
                products.search(new ProductFilter(null, null, true, true), 0, LIST_SIZE);
        return new DashboardResponse(
                products.search(new ProductFilter(null, null, true, false), 0, 1).totalItems(),
                lowStock.totalItems(),
                salesByDay.stream().mapToLong(DashboardResponse.Day::sales).sum(),
                salesByDay.stream().map(DashboardResponse.Day::revenue).reduce(BigDecimal.ZERO, BigDecimal::add),
                totals(start, end).profit(),
                // Stops at this time of day: a full day against an unfinished one would always look like a drop.
                totals(from.minusDays(days).atStartOfDay(zone), now.minusDays(days)),
                salesByDay,
                topProducts(start, end),
                topCategories(start, end),
                lowStock.items(),
                sales.search(null, null, 0, LIST_SIZE).items(),
                inventory.search(null, null, 0, LIST_SIZE).items());
    }

    private DashboardResponse.Totals totals(ZonedDateTime from, ZonedDateTime to) {
        return jdbc.sql("""
                select count(*) as sales, coalesce(sum(s.total), 0) as revenue,
                       coalesce(sum(s.total - (select coalesce(sum(i.quantity * i.unit_cost), 0)
                                               from sale_items i where i.sale_id = s.id)), 0) as profit
                from sales s
                where s.status = 'COMPLETED' and s.created_at >= :from and s.created_at < :to
                """)
                .param("from", from.toOffsetDateTime())
                .param("to", to.toOffsetDateTime())
                .query(DashboardResponse.Totals.class)
                .single();
    }

    private List<DashboardResponse.TopProduct> topProducts(ZonedDateTime from, ZonedDateTime to) {
        return jdbc.sql("""
                select p.id, p.name, sum(i.quantity) as units, sum(i.subtotal) as revenue
                from sales s join sale_items i on i.sale_id = s.id join products p on p.id = i.product_id
                where s.status = 'COMPLETED' and s.created_at >= :from and s.created_at < :to
                group by p.id
                order by units desc, revenue desc, p.id
                limit :size
                """)
                .param("from", from.toOffsetDateTime())
                .param("to", to.toOffsetDateTime())
                .param("size", LIST_SIZE)
                .query(DashboardResponse.TopProduct.class)
                .list();
    }

    private List<DashboardResponse.TopCategory> topCategories(ZonedDateTime from, ZonedDateTime to) {
        return jdbc.sql("""
                select c.id, c.name, sum(i.subtotal) as revenue
                from sales s join sale_items i on i.sale_id = s.id join products p on p.id = i.product_id
                     join categories c on c.id = p.category_id
                where s.status = 'COMPLETED' and s.created_at >= :from and s.created_at < :to
                group by c.id
                order by revenue desc, c.id
                limit :size
                """)
                .param("from", from.toOffsetDateTime())
                .param("to", to.toOffsetDateTime())
                .param("size", LIST_SIZE)
                .query(DashboardResponse.TopCategory.class)
                .list();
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
