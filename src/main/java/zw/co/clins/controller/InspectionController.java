package zw.co.clins.controller;

import zw.co.clins.dto.InspectionRequest;
import zw.co.clins.dto.InspectionResponse;
import zw.co.clins.dto.InspectionResultRequest;
import zw.co.clins.dto.InspectionTemplateRequest;
import zw.co.clins.dto.InspectionTemplateResponse;
import zw.co.clins.dto.QuotationResponse;
import zw.co.clins.service.InspectionService;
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
@RequestMapping("/api/inspections")
@PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'MECHANIC')")
@Tag(name = "Inspections", description = "Checklist templates and the digital job cards produced from them")
public class InspectionController {

    private final InspectionService inspectionService;

    public InspectionController(InspectionService inspectionService) {
        this.inspectionService = inspectionService;
    }

    // --- templates ----------------------------------------------------------

    @GetMapping("/templates")
    public List<InspectionTemplateResponse> listTemplates(
            @RequestParam(defaultValue = "false") boolean activeOnly) {
        return inspectionService.listTemplates(activeOnly);
    }

    @GetMapping("/templates/{id}")
    public InspectionTemplateResponse getTemplate(@PathVariable Long id) {
        return inspectionService.getTemplate(id);
    }

    @PostMapping("/templates")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<InspectionTemplateResponse> createTemplate(
            @Valid @RequestBody InspectionTemplateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(inspectionService.createTemplate(request));
    }

    @PutMapping("/templates/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public InspectionTemplateResponse updateTemplate(@PathVariable Long id,
                                                     @Valid @RequestBody InspectionTemplateRequest request) {
        return inspectionService.updateTemplate(id, request);
    }

    @DeleteMapping("/templates/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> deleteTemplate(@PathVariable Long id) {
        inspectionService.deleteTemplate(id);
        return ResponseEntity.noContent().build();
    }

    // --- job cards ----------------------------------------------------------

    @GetMapping
    @Operation(summary = "Job cards on one work order")
    public List<InspectionResponse> listForWorkOrder(@RequestParam Long workOrderId) {
        return inspectionService.listForWorkOrder(workOrderId);
    }

    @GetMapping("/{id}")
    public InspectionResponse get(@PathVariable Long id) {
        return inspectionService.get(id);
    }

    @PostMapping
    @Operation(summary = "Start a job card from a template")
    public ResponseEntity<InspectionResponse> start(@Valid @RequestBody InspectionRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(inspectionService.start(request));
    }

    @PutMapping("/{id}/results")
    @Operation(summary = "Record verdicts; may be called repeatedly while working through")
    public InspectionResponse record(@PathVariable Long id,
                                     @Valid @RequestBody InspectionResultRequest request) {
        return inspectionService.record(id, request);
    }

    @PostMapping("/{id}/complete")
    public InspectionResponse complete(@PathVariable Long id) {
        return inspectionService.complete(id);
    }

    @PostMapping("/{id}/quote")
    @Operation(summary = "Raise a quotation from everything flagged ATTENTION or FAIL")
    public ResponseEntity<QuotationResponse> quote(@PathVariable Long id,
                                                   @RequestParam(required = false) Integer validDays,
                                                   @RequestParam(required = false) BigDecimal taxRate) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(inspectionService.quoteAdvisories(id, validDays, taxRate));
    }
}
