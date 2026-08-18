package zw.co.clins.controller;

import zw.co.clins.dto.PerformanceReport;
import zw.co.clins.service.PerformanceService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/performance")
@PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
public class PerformanceController {

    private final PerformanceService performanceService;

    public PerformanceController(PerformanceService performanceService) {
        this.performanceService = performanceService;
    }

    @GetMapping
    public PerformanceReport report() {
        return performanceService.build();
    }
}
