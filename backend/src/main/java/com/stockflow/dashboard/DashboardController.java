package com.stockflow.dashboard;

import com.stockflow.shared.web.InvalidFieldException;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.time.ZoneId;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/dashboard")
class DashboardController {

    private final DashboardService dashboardService;

    DashboardController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    /** @param zone IANA time zone that decides when each day starts, such as America/Bogota */
    @GetMapping
    DashboardResponse get(
            @RequestParam(defaultValue = "30") @Min(1) @Max(90) int days,
            @RequestParam(defaultValue = "UTC") String zone) {
        // Only names: PostgreSQL reads offsets such as +05:00 with the opposite sign.
        if (!ZoneId.getAvailableZoneIds().contains(zone) || zone.startsWith("SystemV/")) {
            throw new InvalidFieldException("zone", "dashboard.unknown-zone");
        }
        return dashboardService.get(days, ZoneId.of(zone));
    }
}
