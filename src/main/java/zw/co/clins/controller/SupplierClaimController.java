package zw.co.clins.controller;

import zw.co.clins.dto.SupplierClaimRequest;
import zw.co.clins.dto.SupplierClaimResponse;
import zw.co.clins.entity.SupplierClaim;
import zw.co.clins.service.SupplierClaimService;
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
@RequestMapping("/api/supplier-claims")
@PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
@Tag(name = "Supplier Claims", description = "Recovering warranty part costs from vendors")
public class SupplierClaimController {

    private final SupplierClaimService supplierClaimService;

    public SupplierClaimController(SupplierClaimService supplierClaimService) {
        this.supplierClaimService = supplierClaimService;
    }

    @GetMapping
    public List<SupplierClaimResponse> list(@RequestParam(required = false) SupplierClaim.Status status,
                                            @RequestParam(required = false) Long supplierId) {
        return supplierClaimService.list(status, supplierId);
    }

    @GetMapping("/{id}")
    public SupplierClaimResponse get(@PathVariable Long id) {
        return supplierClaimService.get(id);
    }

    @PostMapping
    public ResponseEntity<SupplierClaimResponse> create(@Valid @RequestBody SupplierClaimRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(supplierClaimService.create(request));
    }

    @PutMapping("/{id}")
    public SupplierClaimResponse update(@PathVariable Long id,
                                        @Valid @RequestBody SupplierClaimRequest request) {
        return supplierClaimService.update(id, request);
    }

    @PostMapping("/{id}/submit")
    @Operation(summary = "Email the claim to the supplier")
    public SupplierClaimResponse submit(@PathVariable Long id) {
        return supplierClaimService.submit(id);
    }

    @PostMapping("/{id}/settle")
    @Operation(summary = "Record the supplier's answer: APPROVED, REJECTED or CREDITED")
    public SupplierClaimResponse settle(@PathVariable Long id,
                                        @RequestParam SupplierClaim.Status outcome,
                                        @RequestParam(required = false) BigDecimal creditedAmount,
                                        @RequestParam(required = false) String supplierReference) {
        return supplierClaimService.settle(id, outcome, creditedAmount, supplierReference);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        supplierClaimService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
