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
@Table(name = "invoices")
public class Invoice {

    public enum Status {
        UNPAID,
        PARTIALLY_PAID,
        PAID,
        CANCELLED
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long customerUserId;

    /** The work order this invoice bills for, if generated from one. */
    private Long workOrderId;

    /** The quotation this invoice originated from, if any. */
    private Long quotationId;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "invoice_lines", joinColumns = @JoinColumn(name = "invoice_id"))
    private List<LineItem> lines = new ArrayList<>();

    @Column(nullable = false)
    private BigDecimal taxRate = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Status status = Status.UNPAID;

    @Column(nullable = false, updatable = false)
    private Instant issuedAt = Instant.now();

    private LocalDate dueDate;

    private Instant paidAt;

    /**
     * Rollup of the {@link Payment} ledger for this invoice. Maintained whenever a
     * payment is recorded or voided so balances are readable without a join.
     */
    @Column(nullable = false)
    private BigDecimal amountPaid = BigDecimal.ZERO;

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

    /** What is still owed. Never negative, so an overpayment reads as settled. */
    public BigDecimal getBalance() {
        BigDecimal balance = getTotal().subtract(amountPaid);
        return balance.signum() < 0 ? BigDecimal.ZERO : balance;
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

    public Long getWorkOrderId() {
        return workOrderId;
    }

    public void setWorkOrderId(Long workOrderId) {
        this.workOrderId = workOrderId;
    }

    public Long getQuotationId() {
        return quotationId;
    }

    public void setQuotationId(Long quotationId) {
        this.quotationId = quotationId;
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

    public Instant getIssuedAt() {
        return issuedAt;
    }

    public void setIssuedAt(Instant issuedAt) {
        this.issuedAt = issuedAt;
    }

    public LocalDate getDueDate() {
        return dueDate;
    }

    public void setDueDate(LocalDate dueDate) {
        this.dueDate = dueDate;
    }

    public Instant getPaidAt() {
        return paidAt;
    }

    public void setPaidAt(Instant paidAt) {
        this.paidAt = paidAt;
    }

    public BigDecimal getAmountPaid() {
        return amountPaid;
    }

    public void setAmountPaid(BigDecimal amountPaid) {
        this.amountPaid = amountPaid;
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
        return toBase(getTotal());
    }

    public BigDecimal getBaseAmountPaid() {
        return toBase(amountPaid);
    }

    public BigDecimal getBaseBalance() {
        return toBase(getBalance());
    }

    private BigDecimal toBase(BigDecimal amount) {
        BigDecimal value = amount != null ? amount : BigDecimal.ZERO;
        if (exchangeRateToBase == null || exchangeRateToBase.signum() <= 0) {
            return value;
        }
        return value.divide(exchangeRateToBase, 2, RoundingMode.HALF_UP);
    }
}
