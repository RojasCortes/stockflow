package com.stockflow.dashboard;

import com.stockflow.inventory.StockMovementResponse;
import com.stockflow.products.ProductResponse;
import com.stockflow.sales.SaleSummary;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Sales figures cover the requested days and leave out cancelled sales; the rest is the current state.
 *
 * @param profit revenue minus what the sold products cost at the time
 * @param previous the same number of days before these, up to this time of day
 * @param salesByDay one entry per day, including days without sales
 */
public record DashboardResponse(long activeProducts, long lowStockProducts, long sales, BigDecimal revenue,
        BigDecimal profit, Totals previous, List<Day> salesByDay, List<TopProduct> topProducts,
        List<TopCategory> topCategories, List<ProductResponse> lowStock, List<SaleSummary> recentSales,
        List<StockMovementResponse> recentMovements) {

    public record Totals(long sales, BigDecimal revenue, BigDecimal profit) {
    }

    public record TopProduct(long id, String name, long units, BigDecimal revenue) {
    }

    public record TopCategory(long id, String name, BigDecimal revenue) {
    }

    public record Day(LocalDate date, long sales, BigDecimal revenue) {
    }
}
