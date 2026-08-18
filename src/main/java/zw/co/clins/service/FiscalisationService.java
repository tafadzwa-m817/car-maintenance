package zw.co.clins.service;

import zw.co.clins.dto.FiscalReceiptResponse;
import zw.co.clins.entity.FiscalReceipt;
import zw.co.clins.entity.Invoice;
import zw.co.clins.exception.BadRequestException;
import zw.co.clins.exception.ResourceNotFoundException;
import zw.co.clins.integration.FiscalDeviceClient;
import zw.co.clins.repository.FiscalReceiptRepository;
import zw.co.clins.repository.InvoiceRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Submits invoices for fiscalisation and keeps the workshop's own durable record
 * of the outcome.
 *
 * <p>The record is deliberately separate from the invoice: a submission that fails
 * because the device was offline can be retried without touching the billing
 * document, and a device that has already accepted a receipt is never asked twice.
 */
@Service
public class FiscalisationService {

    private static final Logger log = LoggerFactory.getLogger(FiscalisationService.class);

    private final FiscalReceiptRepository receiptRepository;
    private final InvoiceRepository invoiceRepository;
    private final FiscalDeviceClient deviceClient;
    private final AuditService auditService;
    private final boolean enabled;

    /**
     * @param deviceClients every registered client; the first is used. The local
     *                      stub is ordered last, so a real device wins automatically.
     */
    public FiscalisationService(FiscalReceiptRepository receiptRepository,
                                InvoiceRepository invoiceRepository,
                                List<FiscalDeviceClient> deviceClients,
                                AuditService auditService,
                                @Value("${app.fiscal.enabled:true}") boolean enabled) {
        this.receiptRepository = receiptRepository;
        this.invoiceRepository = invoiceRepository;
        this.deviceClient = deviceClients.get(0);
        this.auditService = auditService;
        this.enabled = enabled;

        log.info("Fiscalisation {} via {}", enabled ? "enabled" : "disabled",
                deviceClient.getClass().getSimpleName());
    }

    @Transactional(readOnly = true)
    public List<FiscalReceiptResponse> list() {
        return receiptRepository.findAllByOrderByCreatedAtDesc()
                .stream().map(FiscalReceiptResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public Optional<FiscalReceiptResponse> forInvoice(Long invoiceId) {
        return receiptRepository.findFirstByInvoiceIdOrderByIdDesc(invoiceId)
                .map(FiscalReceiptResponse::from);
    }

    /**
     * Fiscalises an invoice. Submitting one that already has a successful receipt
     * is refused rather than silently duplicated — a fiscal receipt is a legal
     * record, not something to issue twice.
     */
    @Transactional
    public FiscalReceiptResponse fiscalise(Long invoiceId) {
        if (!enabled) {
            throw new BadRequestException("Fiscalisation is disabled on this deployment");
        }

        Invoice invoice = invoiceRepository.findById(invoiceId)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice not found: " + invoiceId));

        if (invoice.getStatus() == Invoice.Status.CANCELLED) {
            throw new BadRequestException("A cancelled invoice cannot be fiscalised");
        }

        FiscalReceipt receipt = receiptRepository.findFirstByInvoiceIdOrderByIdDesc(invoiceId)
                .orElseGet(FiscalReceipt::new);

        if (receipt.getStatus() == FiscalReceipt.Status.SUBMITTED) {
            throw new BadRequestException("Invoice #" + invoiceId
                    + " already has fiscal receipt " + receipt.getReceiptNumber());
        }

        receipt.setInvoiceId(invoiceId);
        receipt.setCurrency(invoice.getCurrency());
        receipt.setTotal(invoice.getTotal());
        receipt.setTaxAmount(invoice.getTaxAmount());
        receipt.setDeviceId(deviceClient.deviceId());
        receipt.setAttempts(receipt.getAttempts() + 1);

        try {
            FiscalDeviceClient.FiscalSubmission submission = deviceClient.submit(invoice);

            receipt.setFiscalDayNumber(submission.fiscalDayNumber());
            receipt.setReceiptNumber(submission.receiptNumber());
            receipt.setReceiptGlobalNumber(submission.receiptGlobalNumber());
            receipt.setVerificationCode(submission.verificationCode());
            receipt.setVerificationUrl(submission.verificationUrl());
            receipt.setStatus(FiscalReceipt.Status.SUBMITTED);
            receipt.setSubmittedAt(Instant.now());
            receipt.setErrorMessage(null);

            FiscalReceipt saved = receiptRepository.save(receipt);
            auditService.record("INVOICE_FISCALISED", "Invoice", invoiceId,
                    "receipt " + saved.getReceiptNumber() + " on day " + saved.getFiscalDayNumber()
                            + " via " + saved.getDeviceId());
            return FiscalReceiptResponse.from(saved);

        } catch (RuntimeException ex) {
            // A failure is recorded, not thrown away: it is what a retry works from.
            receipt.setStatus(FiscalReceipt.Status.FAILED);
            receipt.setErrorMessage(ex.getMessage());
            FiscalReceipt saved = receiptRepository.save(receipt);

            log.warn("Fiscalisation failed for invoice {}: {}", invoiceId, ex.getMessage());
            auditService.record("INVOICE_FISCALISATION_FAILED", "Invoice", invoiceId, ex.getMessage());

            throw new BadRequestException("Fiscalisation failed: " + ex.getMessage()
                    + " (receipt #" + saved.getId() + " kept for retry)");
        }
    }

    /** Retries everything that previously failed. Called on a timer. */
    @Transactional
    public int retryFailed() {
        List<FiscalReceipt> failed = receiptRepository
                .findByStatusOrderByCreatedAtAsc(FiscalReceipt.Status.FAILED);

        int recovered = 0;
        for (FiscalReceipt receipt : failed) {
            try {
                fiscalise(receipt.getInvoiceId());
                recovered++;
            } catch (RuntimeException ex) {
                // Still failing; it stays queued for the next run.
                log.debug("Fiscal retry still failing for invoice {}", receipt.getInvoiceId());
            }
        }
        if (recovered > 0) {
            log.info("Recovered {} previously failed fiscal submission(s)", recovered);
        }
        return recovered;
    }
}
