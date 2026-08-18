package zw.co.clins.controller;

import zw.co.clins.dto.SparePartRequest;
import zw.co.clins.dto.SparePartResponse;
import zw.co.clins.dto.StockMovementRequest;
import zw.co.clins.entity.InventoryTransaction;
import zw.co.clins.service.SparePartService;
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
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/spare-parts")
@PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'MECHANIC')")
public class SparePartController {

    private final SparePartService sparePartService;

    public SparePartController(SparePartService sparePartService) {
        this.sparePartService = sparePartService;
    }

    @GetMapping
    public List<SparePartResponse> list() {
        return sparePartService.list();
    }

    /** Parts at or below their reorder level. */
    @GetMapping("/reorder")
    public List<SparePartResponse> reorderList() {
        return sparePartService.listBelowReorder();
    }

    @GetMapping("/{id}")
    public SparePartResponse get(@PathVariable Long id) {
        return sparePartService.get(id);
    }

    @GetMapping("/{id}/history")
    public List<InventoryTransaction> history(@PathVariable Long id) {
        return sparePartService.history(id);
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<SparePartResponse> create(@Valid @RequestBody SparePartRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(sparePartService.create(request));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public SparePartResponse update(@PathVariable Long id, @Valid @RequestBody SparePartRequest request) {
        return sparePartService.update(id, request);
    }

    /** Receive/issue/adjust stock. Mechanics may issue parts to jobs. */
    @PostMapping("/{id}/stock")
    public SparePartResponse move(@PathVariable Long id, @Valid @RequestBody StockMovementRequest request) {
        return sparePartService.recordMovement(id, request);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        sparePartService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
