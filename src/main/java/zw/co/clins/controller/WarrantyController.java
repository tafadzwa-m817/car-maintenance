package zw.co.clins.controller;

import zw.co.clins.dto.WarrantyCoverage;
import zw.co.clins.service.WarrantyService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/warranty")
@Tag(name = "Warranty", description = "Labour and parts cover derived from completed work orders")
public class WarrantyController {

    private final WarrantyService warrantyService;

    public WarrantyController(WarrantyService warrantyService) {
        this.warrantyService = warrantyService;
    }

    @GetMapping("/vehicles/{vehicleId}")
    @Operation(summary = "Warranty cover for one vehicle")
    public WarrantyCoverage forVehicle(@PathVariable Long vehicleId,
                                       @RequestParam(defaultValue = "true") boolean activeOnly) {
        return warrantyService.forVehicle(vehicleId, activeOnly);
    }

    @GetMapping("/active")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'MECHANIC')")
    @Operation(summary = "Every vehicle with live warranty cover")
    public List<WarrantyCoverage> active() {
        return warrantyService.activeCoverage();
    }

    @PostMapping("/claims")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    @Operation(summary = "Flag a work order as rework covered by an earlier job's warranty")
    public ResponseEntity<Void> flagClaim(@RequestParam Long workOrderId,
                                          @RequestParam Long originalWorkOrderId) {
        warrantyService.flagAsClaim(workOrderId, originalWorkOrderId);
        return ResponseEntity.noContent().build();
    }
}
