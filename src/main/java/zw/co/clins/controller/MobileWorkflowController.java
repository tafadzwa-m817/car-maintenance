package zw.co.clins.controller;

import zw.co.clins.dto.JobResponse;
import zw.co.clins.dto.MobileTask;
import zw.co.clins.dto.StatusUpdateRequest;
import zw.co.clins.service.MaintenanceService;
import zw.co.clins.service.MobileWorkflowService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/** Compact endpoints for the technician mobile app. */
@RestController
@RequestMapping("/api/mobile")
@PreAuthorize("hasAnyRole('MECHANIC', 'MANAGER', 'ADMIN')")
public class MobileWorkflowController {

    private final MobileWorkflowService mobileService;
    private final MaintenanceService maintenanceService;

    public MobileWorkflowController(MobileWorkflowService mobileService,
                                    MaintenanceService maintenanceService) {
        this.mobileService = mobileService;
        this.maintenanceService = maintenanceService;
    }

    @GetMapping("/my-tasks")
    public List<MobileTask> myTasks() {
        return mobileService.myTasks();
    }

    @GetMapping("/summary")
    public Map<String, Long> summary() {
        return mobileService.summary();
    }

    /** Quick status/notes update from the field (delegates to the work-order rules). */
    @PutMapping("/tasks/{id}/status")
    public JobResponse updateStatus(@PathVariable Long id, @Valid @RequestBody StatusUpdateRequest request) {
        return maintenanceService.updateStatus(id, request);
    }
}
