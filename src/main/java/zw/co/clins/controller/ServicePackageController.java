package zw.co.clins.controller;

import zw.co.clins.dto.JobResponse;
import zw.co.clins.dto.QuotationResponse;
import zw.co.clins.dto.ServicePackageRequest;
import zw.co.clins.dto.ServicePackageResponse;
import zw.co.clins.service.ServicePackageService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/api/service-packages")
@PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'MECHANIC')")
@Tag(name = "Service Packages", description = "Named bundles of labour and parts")
public class ServicePackageController {

    private final ServicePackageService servicePackageService;

    public ServicePackageController(ServicePackageService servicePackageService) {
        this.servicePackageService = servicePackageService;
    }

    @GetMapping
    public List<ServicePackageResponse> list(@RequestParam(defaultValue = "false") boolean activeOnly) {
        return servicePackageService.list(activeOnly);
    }

    @GetMapping("/{id}")
    public ServicePackageResponse get(@PathVariable Long id) {
        return servicePackageService.get(id);
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<ServicePackageResponse> create(@Valid @RequestBody ServicePackageRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(servicePackageService.create(request));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ServicePackageResponse update(@PathVariable Long id,
                                         @Valid @RequestBody ServicePackageRequest request) {
        return servicePackageService.update(id, request);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        servicePackageService.delete(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/apply")
    @Operation(summary = "Fit the package to a work order, issuing every part from stock")
    public JobResponse apply(@PathVariable Long id, @RequestParam Long workOrderId) {
        return servicePackageService.applyToWorkOrder(workOrderId, id);
    }

    @PostMapping("/{id}/quote")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    @Operation(summary = "Quote the package to a customer")
    public ResponseEntity<QuotationResponse> quote(@PathVariable Long id,
                                                   @RequestParam Long customerUserId,
                                                   @RequestParam(required = false) Long vehicleId,
                                                   @RequestParam(required = false) BigDecimal taxRate,
                                                   @RequestParam(required = false) Integer validDays) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(servicePackageService.quote(id, customerUserId, vehicleId, taxRate, validDays));
    }
}
