package zw.co.clins.controller;

import zw.co.clins.service.ReportService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/reports")
@PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
public class ReportController {

    private final ReportService reportService;

    public ReportController(ReportService reportService) {
        this.reportService = reportService;
    }

    @GetMapping("/work-orders")
    public Map<String, Object> workOrders() {
        return reportService.workOrderSummary();
    }

    @GetMapping("/inventory-valuation")
    public Map<String, Object> inventoryValuation() {
        return reportService.inventoryValuation();
    }

    @GetMapping("/revenue")
    public Map<String, Object> revenue() {
        return reportService.revenueSummary();
    }
}
