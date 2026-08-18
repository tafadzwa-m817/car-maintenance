package zw.co.clins.controller;

import zw.co.clins.dto.PageResponse;
import zw.co.clins.dto.VehicleHistory;
import zw.co.clins.dto.VehicleRequest;
import zw.co.clins.dto.VehicleResponse;
import zw.co.clins.service.VehicleService;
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

import java.util.List;

@RestController
@RequestMapping("/api/vehicles")
@Tag(name = "Vehicles", description = "Customer vehicles and their service logbooks")
public class VehicleController {

    private final VehicleService vehicleService;

    public VehicleController(VehicleService vehicleService) {
        this.vehicleService = vehicleService;
    }

    /** Any authenticated user; the service scopes results to what they may see. */
    @GetMapping
    public List<VehicleResponse> list() {
        return vehicleService.listVisibleVehicles();
    }

    @GetMapping("/search")
    @Operation(summary = "Paged search by plate, VIN, make or model")
    public PageResponse<VehicleResponse> search(
            @RequestParam(required = false) Long ownerId,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size) {
        return vehicleService.search(ownerId, q, page, size);
    }

    @GetMapping("/{id}")
    public VehicleResponse get(@PathVariable Long id) {
        return vehicleService.getVehicle(id);
    }

    /** The vehicle's service logbook: work orders, parts, invoices and payments. */
    @GetMapping("/{id}/history")
    @Operation(summary = "Full service history for one vehicle")
    public VehicleHistory history(@PathVariable Long id) {
        return vehicleService.history(id);
    }

    /** Customers register their own vehicles. (Admins may also create; ownership = caller.) */
    @PostMapping
    @PreAuthorize("hasAnyRole('CUSTOMER', 'ADMIN')")
    public ResponseEntity<VehicleResponse> create(@Valid @RequestBody VehicleRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(vehicleService.createForCurrentCustomer(request));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('CUSTOMER', 'ADMIN', 'MANAGER')")
    public VehicleResponse update(@PathVariable Long id, @Valid @RequestBody VehicleRequest request) {
        return vehicleService.update(id, request);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('CUSTOMER', 'ADMIN')")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        vehicleService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
