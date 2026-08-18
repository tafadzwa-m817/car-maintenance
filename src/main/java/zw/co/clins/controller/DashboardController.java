package zw.co.clins.controller;

import zw.co.clins.service.DashboardService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {

    private final DashboardService dashboardService;

    public DashboardController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    /** Role-aware landing page summary for any authenticated user. */
    @GetMapping("/home")
    public Map<String, Object> home() {
        return dashboardService.home();
    }

    /** Main operational dashboard (staff). */
    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public Map<String, Object> dashboard() {
        return dashboardService.operational();
    }

    /** Income dashboard (staff). */
    @GetMapping("/income")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public Map<String, Object> income() {
        return dashboardService.income();
    }
}
