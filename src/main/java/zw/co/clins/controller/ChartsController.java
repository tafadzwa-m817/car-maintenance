package zw.co.clins.controller;

import zw.co.clins.dto.ChartSeries;
import zw.co.clins.service.ChartsService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/charts")
@PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
public class ChartsController {

    private final ChartsService chartsService;

    public ChartsController(ChartsService chartsService) {
        this.chartsService = chartsService;
    }

    @GetMapping("/work-orders-by-status")
    public ChartSeries workOrdersByStatus() {
        return chartsService.workOrdersByStatus();
    }

    @GetMapping("/work-orders-by-priority")
    public ChartSeries workOrdersByPriority() {
        return chartsService.workOrdersByPriority();
    }

    @GetMapping("/revenue-by-status")
    public ChartSeries revenueByStatus() {
        return chartsService.revenueByInvoiceStatus();
    }
}
