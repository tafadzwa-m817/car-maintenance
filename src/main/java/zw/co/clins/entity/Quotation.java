package zw.co.clins.entity;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "quotations")
public class Quotation {

    public enum Status {
        DRAFT,
        SENT,
        ACCEPTED,
        REJECTED,
        CONVERTED
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long customerUserId;

    private Long vehicleId;

    private String title;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "quotation_lines", joinColumns = @JoinColumn(name = "quotation_id"))
    private List<LineItem> lines = new ArrayList<>();

    @Column(nullable = false)
    private BigDecimal taxRate = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Status status = Status.DRAFT;

    private LocalDate validUntil;


    /** Currency this document was written in; amounts above are in it. */
    @Column(nullable = false, length = 8)
    private String currency = "USD";

    /**
     * Units of {@link #currency} per one unit of the base currency, captured when
     * the document was raised. Historical totals therefore never move when the
     * rate does, and reporting can still convert everything to one currency.
     */
    @Column(nullable = false)
    private BigDecimal exchangeRateToBase = BigDecimal.ONE;

    /** Set when the customer accepts and a work order is raised from this quote. */
    private Long workOrderId;

    /** Why the customer turned the quote down; shown to staff on the quotations list. */
    @Column(length = 1000)
    private String rejectionReason;

    /** When the customer accepted or rejected. */
    private Instant decidedAt;

    @Column(nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    // --- derived totals ---

    public BigDecimal getSubtotal() {
        return lines.stream().map(LineItem::getLineTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public BigDecimal getTaxAmount() {
        return getSubtotal().multiply(taxRate)
                .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
    }

    public BigDecimal getTotal() {
        return getSubtotal().add(getTaxAmount());
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getCustomerUserId() {
        return customerUserId;
    }

    public void setCustomerUserId(Long customerUserId) {
        this.customerUserId = customerUserId;
    }

    public Long getVehicleId() {
        return vehicleId;
    }

    public void setVehicleId(Long vehicleId) {
        this.vehicleId = vehicleId;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public List<LineItem> getLines() {
        return lines;
    }

    public void setLines(List<LineItem> lines) {
        this.lines = lines;
    }

    public BigDecimal getTaxRate() {
        return taxRate;
    }

    public void setTaxRate(BigDecimal taxRate) {
        this.taxRate = taxRate;
    }

    public Status getStatus() {
        return status;
    }

    public void setStatus(Status status) {
        this.status = status;
    }

    public LocalDate getValidUntil() {
        return validUntil;
    }

    public void setValidUntil(LocalDate validUntil) {
        this.validUntil = validUntil;
    }

    public Long getWorkOrderId() {
        return workOrderId;
    }

    public void setWorkOrderId(Long workOrderId) {
        this.workOrderId = workOrderId;
    }

    public String getRejectionReason() {
        return rejectionReason;
    }

    public void setRejectionReason(String rejectionReason) {
        this.rejectionReason = rejectionReason;
    }

    public Instant getDecidedAt() {
        return decidedAt;
    }

    public void setDecidedAt(Instant decidedAt) {
        this.decidedAt = decidedAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public String getCurrency() {
        return currency;
    }

    public void setCurrency(String currency) {
        this.currency = currency;
    }

    public BigDecimal getExchangeRateToBase() {
        return exchangeRateToBase;
    }

    public void setExchangeRateToBase(BigDecimal exchangeRateToBase) {
        this.exchangeRateToBase = exchangeRateToBase;
    }

    /** The total restated in the base currency, for reporting across currencies. */
    public BigDecimal getBaseTotal() {
        if (exchangeRateToBase == null || exchangeRateToBase.signum() <= 0) {
            return getTotal();
        }
        return getTotal().divide(exchangeRateToBase, 2, RoundingMode.HALF_UP);
    }
}
