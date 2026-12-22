package com.stockflow.sales;

import com.stockflow.auth.AuthenticatedUser;
import com.stockflow.shared.web.PageResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/sales")
public class SaleController {

    private final SaleService saleService;

    public SaleController(SaleService saleService) {
        this.saleService = saleService;
    }

    /** Newest first. With {@code customerId}, it is that customer's purchase history. */
    @GetMapping
    public PageResponse<SaleSummary> search(
            @RequestParam(required = false) Long customerId,
            @RequestParam(required = false) SaleStatus status,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return saleService.search(customerId, status, page, size);
    }

    @GetMapping("/{id}")
    public SaleResponse get(@PathVariable long id) {
        return saleService.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SaleResponse create(@Valid @RequestBody SaleRequest request,
            @AuthenticationPrincipal AuthenticatedUser user) {
        return saleService.create(request, user.id());
    }

    @PostMapping("/{id}/cancel")
    @PreAuthorize("hasRole('ADMIN')")
    public SaleResponse cancel(@PathVariable long id, @AuthenticationPrincipal AuthenticatedUser user) {
        return saleService.cancel(id, user.id());
    }
}
