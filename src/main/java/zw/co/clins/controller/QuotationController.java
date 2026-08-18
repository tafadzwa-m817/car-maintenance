package zw.co.clins.controller;

import zw.co.clins.dto.QuotationDecisionRequest;
import zw.co.clins.dto.QuotationRequest;
import zw.co.clins.dto.QuotationResponse;
import zw.co.clins.entity.Quotation;
import zw.co.clins.service.QuotationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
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
@RequestMapping("/api/quotations")
@Tag(name = "Quotations", description = "Estimates, customer approval and PDF delivery")
public class QuotationController {

    private final QuotationService quotationService;

    public QuotationController(QuotationService quotationService) {
        this.quotationService = quotationService;
    }

    /** Any authenticated user; the service scopes to the caller. */
    @GetMapping
    public List<QuotationResponse> list() {
        return quotationService.list();
    }

    @GetMapping("/{id}")
    public QuotationResponse get(@PathVariable Long id) {
        return quotationService.get(id);
    }

    @GetMapping("/{id}/pdf")
    @Operation(summary = "Render the quotation as a PDF")
    public ResponseEntity<byte[]> pdf(@PathVariable Long id) {
        byte[] pdf = quotationService.renderPdf(id);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"quotation-" + id + ".pdf\"")
                .body(pdf);
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<QuotationResponse> create(@Valid @RequestBody QuotationRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(quotationService.create(request));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public QuotationResponse update(@PathVariable Long id, @Valid @RequestBody QuotationRequest request) {
        return quotationService.update(id, request);
    }

    @PutMapping("/{id}/status")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public QuotationResponse setStatus(@PathVariable Long id, @RequestParam Quotation.Status value) {
        return quotationService.setStatus(id, value);
    }

    @PostMapping("/{id}/send")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    @Operation(summary = "Send the quotation to the customer with the PDF attached")
    public QuotationResponse send(@PathVariable Long id) {
        return quotationService.send(id);
    }

    /**
     * Customer self-service. The service checks ownership, so a customer can only
     * decide on their own quotation; staff may also decide on their behalf.
     */
    @PostMapping("/{id}/accept")
    @Operation(summary = "Accept a sent quotation; raises a work order when a vehicle is named")
    public QuotationResponse accept(@PathVariable Long id) {
        return quotationService.accept(id);
    }

    @PostMapping("/{id}/reject")
    @Operation(summary = "Decline a sent quotation")
    public QuotationResponse reject(@PathVariable Long id,
                                    @RequestBody(required = false) QuotationDecisionRequest request) {
        return quotationService.reject(id, request != null ? request.reason() : null);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        quotationService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
