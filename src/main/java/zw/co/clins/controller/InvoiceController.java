package zw.co.clins.controller;

import zw.co.clins.dto.GenerateInvoiceRequest;
import zw.co.clins.dto.InvoiceResponse;
import zw.co.clins.dto.PageResponse;
import zw.co.clins.dto.PaymentRequest;
import zw.co.clins.dto.PaymentResponse;
import zw.co.clins.entity.Invoice;
import zw.co.clins.service.InvoiceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/invoices")
@Tag(name = "Invoices", description = "Billing documents, payments and PDF delivery")
public class InvoiceController {

    private final InvoiceService invoiceService;

    public InvoiceController(InvoiceService invoiceService) {
        this.invoiceService = invoiceService;
    }

    /** Any authenticated user; the service scopes to the caller. */
    @GetMapping
    public List<InvoiceResponse> list() {
        return invoiceService.list();
    }

    @GetMapping("/search")
    @Operation(summary = "Paged, filtered invoices (a customer is always scoped to their own)")
    public PageResponse<InvoiceResponse> search(
            @RequestParam(required = false) Long customerUserId,
            @RequestParam(required = false) Invoice.Status status,
            @RequestParam(required = false) Long workOrderId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size) {
        return invoiceService.search(customerUserId, status, workOrderId, page, size);
    }

    @GetMapping("/{id}")
    public InvoiceResponse get(@PathVariable Long id) {
        return invoiceService.get(id);
    }

    @GetMapping("/{id}/pdf")
    @Operation(summary = "Render the invoice as a PDF")
    public ResponseEntity<byte[]> pdf(@PathVariable Long id) {
        byte[] pdf = invoiceService.renderPdf(id);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"invoice-" + id + ".pdf\"")
                .body(pdf);
    }

    @PostMapping("/{id}/email")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    @Operation(summary = "Email the invoice PDF to the customer")
    public Map<String, String> email(@PathVariable Long id) {
        return Map.of("sentTo", invoiceService.email(id));
    }

    @PostMapping("/generate")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<InvoiceResponse> generate(@Valid @RequestBody GenerateInvoiceRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(invoiceService.generateFromWorkOrder(request));
    }

    @PostMapping("/from-quotation/{quotationId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<InvoiceResponse> fromQuotation(
            @PathVariable Long quotationId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dueDate) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(invoiceService.generateFromQuotation(quotationId, dueDate));
    }

    // --- payments -----------------------------------------------------------

    @GetMapping("/{id}/payments")
    @Operation(summary = "The payment ledger for one invoice")
    public List<PaymentResponse> payments(@PathVariable Long id) {
        return invoiceService.listPayments(id);
    }

    @PostMapping("/{id}/payments")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    @Operation(summary = "Record money received; omit the amount to settle the balance")
    public ResponseEntity<PaymentResponse> recordPayment(@PathVariable Long id,
                                                         @Valid @RequestBody PaymentRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(invoiceService.recordPayment(id, request));
    }

    @DeleteMapping("/{id}/payments/{paymentId}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Void a payment recorded in error")
    public ResponseEntity<Void> voidPayment(@PathVariable Long id, @PathVariable Long paymentId) {
        invoiceService.voidPayment(id, paymentId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/pay")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    @Operation(summary = "Settle the full outstanding balance in one step")
    public InvoiceResponse pay(@PathVariable Long id) {
        return invoiceService.markPaid(id);
    }

    @PostMapping("/{id}/cancel")
    @PreAuthorize("hasRole('ADMIN')")
    public InvoiceResponse cancel(@PathVariable Long id) {
        return invoiceService.cancel(id);
    }
}
