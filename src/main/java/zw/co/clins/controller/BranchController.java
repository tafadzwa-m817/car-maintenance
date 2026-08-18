package zw.co.clins.controller;

import zw.co.clins.dto.BranchRequest;
import zw.co.clins.dto.BranchResponse;
import zw.co.clins.service.BranchService;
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
@RequestMapping("/api/branches")
@PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
@Tag(name = "Branches", description = "Workshop locations for multi-site operations")
public class BranchController {

    private final BranchService branchService;

    public BranchController(BranchService branchService) {
        this.branchService = branchService;
    }

    @GetMapping
    public List<BranchResponse> list(@RequestParam(defaultValue = "false") boolean activeOnly) {
        return branchService.list(activeOnly);
    }

    @GetMapping("/{id}")
    public BranchResponse get(@PathVariable Long id) {
        return branchService.get(id);
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<BranchResponse> create(@Valid @RequestBody BranchRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(branchService.create(request));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public BranchResponse update(@PathVariable Long id, @Valid @RequestBody BranchRequest request) {
        return branchService.update(id, request);
    }

    @PutMapping("/{id}/staff/{userId}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Set a user's home branch")
    public ResponseEntity<Void> assign(@PathVariable Long id, @PathVariable Long userId) {
        branchService.assignUser(id, userId);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/staff/{userId}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Clear a user's home branch")
    public ResponseEntity<Void> unassign(@PathVariable Long userId) {
        branchService.assignUser(null, userId);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        branchService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
