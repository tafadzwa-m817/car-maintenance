package zw.co.clins.controller;

import zw.co.clins.dto.FiscalReceiptResponse;
import zw.co.clins.service.FiscalisationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/fiscal")
@PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
@Tag(name = "Fiscalisation", description = "Tax-compliance receipts for invoices")
public class FiscalController {

    private final FiscalisationService fiscalisationService;

    public FiscalController(FiscalisationService fiscalisationService) {
        this.fiscalisationService = fiscalisationService;
    }

    @GetMapping("/receipts")
    public List<FiscalReceiptResponse> list() {
        return fiscalisationService.list();
    }

    @GetMapping("/receipts/invoice/{invoiceId}")
    public ResponseEntity<FiscalReceiptResponse> forInvoice(@PathVariable Long invoiceId) {
        return fiscalisationService.forInvoice(invoiceId)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    @PostMapping("/invoices/{invoiceId}")
    @Operation(summary = "Submit an invoice for fiscalisation")
    public FiscalReceiptResponse fiscalise(@PathVariable Long invoiceId) {
        return fiscalisationService.fiscalise(invoiceId);
    }

    @PostMapping("/retry-failed")
    @Operation(summary = "Retry every submission that previously failed")
    public Map<String, Integer> retryFailed() {
        return Map.of("recovered", fiscalisationService.retryFailed());
    }
}
