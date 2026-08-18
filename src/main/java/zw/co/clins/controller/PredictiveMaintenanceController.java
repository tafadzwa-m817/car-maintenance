package zw.co.clins.controller;

import zw.co.clins.dto.PredictiveAlert;
import zw.co.clins.service.PredictiveMaintenanceService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/predictive")
@PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'MECHANIC')")
public class PredictiveMaintenanceController {

    private final PredictiveMaintenanceService predictiveService;

    public PredictiveMaintenanceController(PredictiveMaintenanceService predictiveService) {
        this.predictiveService = predictiveService;
    }

    @GetMapping("/alerts")
    public List<PredictiveAlert> alerts() {
        return predictiveService.alerts();
    }
}
