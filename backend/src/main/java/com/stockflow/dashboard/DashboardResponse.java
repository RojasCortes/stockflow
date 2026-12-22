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
 * @param salesByDay one entry per day, including days without sales
 */
public record DashboardResponse(long activeProducts, long lowStockProducts, long sales, BigDecimal revenue,
        List<Day> salesByDay, List<ProductResponse> lowStock, List<SaleSummary> recentSales,
        List<StockMovementResponse> recentMovements) {

    public record Day(LocalDate date, long sales, BigDecimal revenue) {
    }
}
