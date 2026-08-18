package zw.co.clins.controller;

import zw.co.clins.dto.AssignMechanicRequest;
import zw.co.clins.dto.JobRequest;
import zw.co.clins.dto.JobResponse;
import zw.co.clins.dto.PageResponse;
import zw.co.clins.dto.StatusUpdateRequest;
import zw.co.clins.dto.UpdateWorkOrderRequest;
import zw.co.clins.dto.WorkOrderPartRequest;
import zw.co.clins.entity.JobStatus;
import zw.co.clins.service.MaintenanceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Work Orders. (Path kept as /api/jobs for backward compatibility.) */
@RestController
@RequestMapping("/api/jobs")
@Tag(name = "Work Orders", description = "The unit of maintenance work, its parts, status and SLA")
public class MaintenanceController {

    private final MaintenanceService maintenanceService;

    public MaintenanceController(MaintenanceService maintenanceService) {
        this.maintenanceService = maintenanceService;
    }

    @GetMapping
    public List<JobResponse> list() {
        return maintenanceService.listVisibleJobs();
    }

    @GetMapping("/search")
    @Operation(summary = "Paged, filtered work orders scoped to the caller's role")
    public PageResponse<JobResponse> search(
            @RequestParam(required = false) JobStatus status,
            @RequestParam(required = false) Long mechanicId,
            @RequestParam(required = false) Long vehicleId,
            @RequestParam(required = false) Long branchId,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size) {
        return maintenanceService.search(status, mechanicId, vehicleId, branchId, q, page, size);
    }

    @GetMapping("/{id}")
    public JobResponse get(@PathVariable Long id) {
        return maintenanceService.getJob(id);
    }

    /** Customers raise vehicle work orders; staff may also raise equipment work orders. */
    @PostMapping
    @PreAuthorize("hasAnyRole('CUSTOMER', 'ADMIN', 'MANAGER')")
    public ResponseEntity<JobResponse> create(@Valid @RequestBody JobRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(maintenanceService.createRequest(request));
    }

    /** Edit planning fields (priority, type, due date, description). */
    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('MANAGER', 'ADMIN')")
    public JobResponse update(@PathVariable Long id, @Valid @RequestBody UpdateWorkOrderRequest request) {
        return maintenanceService.updateWorkOrder(id, request);
    }

    @PutMapping("/{id}/assign")
    @PreAuthorize("hasAnyRole('MANAGER', 'ADMIN')")
    public JobResponse assign(@PathVariable Long id, @Valid @RequestBody AssignMechanicRequest request) {
        return maintenanceService.assignMechanic(id, request);
    }

    @PutMapping("/{id}/status")
    @PreAuthorize("hasAnyRole('MECHANIC', 'MANAGER', 'ADMIN')")
    public JobResponse updateStatus(@PathVariable Long id, @Valid @RequestBody StatusUpdateRequest request) {
        return maintenanceService.updateStatus(id, request);
    }

    /** Consume a spare part on a work order (also issues it from stock). */
    @PostMapping("/{id}/parts")
    @PreAuthorize("hasAnyRole('MECHANIC', 'MANAGER', 'ADMIN')")
    public JobResponse addPart(@PathVariable Long id, @Valid @RequestBody WorkOrderPartRequest request) {
        return maintenanceService.addPart(id, request);
    }
}
