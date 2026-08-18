package zw.co.clins.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * The fiscal record of an invoice, as required for tax compliance in Zimbabwe.
 *
 * <p>Submission goes through a {@code FiscalDeviceClient}, so the record here is
 * the workshop's own durable copy: what was sent, what the device returned, and
 * whether it succeeded. Keeping it separate from the invoice means a failed
 * submission can be retried without touching the billing record.
 */
@Entity
@Table(name = "fiscal_receipts", indexes = {
        @Index(name = "idx_fiscal_invoice", columnList = "invoiceId")
})
public class FiscalReceipt {

    public enum Status {
        PENDING,
        SUBMITTED,
        FAILED
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long invoiceId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Status status = Status.PENDING;

    private String deviceId;

    /** Fiscal day the receipt was recorded against. */
    private Integer fiscalDayNumber;

    /** Receipt counter within the fiscal day. */
    private Long receiptNumber;

    /** Global counter across the device's life. */
    private Long receiptGlobalNumber;

    /** Signature the device returned; printed on the receipt. */
    @Column(length = 500)
    private String verificationCode;

    /** URL a customer can use to verify the receipt with the revenue authority. */
    @Column(length = 500)
    private String verificationUrl;

    @Column(nullable = false, length = 8)
    private String currency = "USD";

    @Column(nullable = false)
    private BigDecimal total = BigDecimal.ZERO;

    @Column(nullable = false)
    private BigDecimal taxAmount = BigDecimal.ZERO;

    @Column(length = 2000)
    private String errorMessage;

    @Column(nullable = false)
    private int attempts = 0;

    @Column(nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    private Instant submittedAt;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getInvoiceId() {
        return invoiceId;
    }

    public void setInvoiceId(Long invoiceId) {
        this.invoiceId = invoiceId;
    }

    public Status getStatus() {
        return status;
    }

    public void setStatus(Status status) {
        this.status = status;
    }

    public String getDeviceId() {
        return deviceId;
    }

    public void setDeviceId(String deviceId) {
        this.deviceId = deviceId;
    }

    public Integer getFiscalDayNumber() {
        return fiscalDayNumber;
    }

    public void setFiscalDayNumber(Integer fiscalDayNumber) {
        this.fiscalDayNumber = fiscalDayNumber;
    }

    public Long getReceiptNumber() {
        return receiptNumber;
    }

    public void setReceiptNumber(Long receiptNumber) {
        this.receiptNumber = receiptNumber;
    }

    public Long getReceiptGlobalNumber() {
        return receiptGlobalNumber;
    }

    public void setReceiptGlobalNumber(Long receiptGlobalNumber) {
        this.receiptGlobalNumber = receiptGlobalNumber;
    }

    public String getVerificationCode() {
        return verificationCode;
    }

    public void setVerificationCode(String verificationCode) {
        this.verificationCode = verificationCode;
    }

    public String getVerificationUrl() {
        return verificationUrl;
    }

    public void setVerificationUrl(String verificationUrl) {
        this.verificationUrl = verificationUrl;
    }

    public String getCurrency() {
        return currency;
    }

    public void setCurrency(String currency) {
        this.currency = currency;
    }

    public BigDecimal getTotal() {
        return total;
    }

    public void setTotal(BigDecimal total) {
        this.total = total;
    }

    public BigDecimal getTaxAmount() {
        return taxAmount;
    }

    public void setTaxAmount(BigDecimal taxAmount) {
        this.taxAmount = taxAmount;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    public void setErrorMessage(String errorMessage) {
        this.errorMessage = errorMessage;
    }

    public int getAttempts() {
        return attempts;
    }

    public void setAttempts(int attempts) {
        this.attempts = attempts;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public Instant getSubmittedAt() {
        return submittedAt;
    }

    public void setSubmittedAt(Instant submittedAt) {
        this.submittedAt = submittedAt;
    }
}
