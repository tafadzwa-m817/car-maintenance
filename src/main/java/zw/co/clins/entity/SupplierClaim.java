package zw.co.clins.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/**
 * The other half of a warranty failure: when a part fails inside its warranty the
 * workshop absorbs the rework, and this is how that cost is recovered from the
 * vendor that supplied it.
 */
@Entity
@Table(name = "supplier_claims", indexes = {
        @Index(name = "idx_supplier_claim_supplier", columnList = "supplier_id")
})
public class SupplierClaim {

    public enum Status {
        DRAFT,
        SUBMITTED,
        APPROVED,
        REJECTED,
        CREDITED
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true)
    private String reference;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "supplier_id", nullable = false)
    private Supplier supplier;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "spare_part_id", nullable = false)
    private SparePart sparePart;

    /** The original job the failed part was fitted on. */
    private Long originalWorkOrderId;

    /** The rework job raised to put it right. */
    private Long reworkWorkOrderId;

    /** The order the part was bought on, when known. */
    private Long purchaseOrderId;

    @Column(nullable = false)
    private int quantity = 1;

    @Column(nullable = false)
    private BigDecimal claimedAmount = BigDecimal.ZERO;

    /** What the supplier actually credited; may differ from the amount claimed. */
    private BigDecimal creditedAmount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Status status = Status.DRAFT;

    @Column(nullable = false, length = 2000)
    private String faultDescription;

    private String supplierReference;

    @Column(length = 1000)
    private String notes;

    private LocalDate partFittedOn;

    private Long raisedByUserId;

    @Column(nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    private Instant submittedAt;

    private Instant settledAt;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getReference() {
        return reference;
    }

    public void setReference(String reference) {
        this.reference = reference;
    }

    public Supplier getSupplier() {
        return supplier;
    }

    public void setSupplier(Supplier supplier) {
        this.supplier = supplier;
    }

    public SparePart getSparePart() {
        return sparePart;
    }

    public void setSparePart(SparePart sparePart) {
        this.sparePart = sparePart;
    }

    public Long getOriginalWorkOrderId() {
        return originalWorkOrderId;
    }

    public void setOriginalWorkOrderId(Long originalWorkOrderId) {
        this.originalWorkOrderId = originalWorkOrderId;
    }

    public Long getReworkWorkOrderId() {
        return reworkWorkOrderId;
    }

    public void setReworkWorkOrderId(Long reworkWorkOrderId) {
        this.reworkWorkOrderId = reworkWorkOrderId;
    }

    public Long getPurchaseOrderId() {
        return purchaseOrderId;
    }

    public void setPurchaseOrderId(Long purchaseOrderId) {
        this.purchaseOrderId = purchaseOrderId;
    }

    public int getQuantity() {
        return quantity;
    }

    public void setQuantity(int quantity) {
        this.quantity = quantity;
    }

    public BigDecimal getClaimedAmount() {
        return claimedAmount;
    }

    public void setClaimedAmount(BigDecimal claimedAmount) {
        this.claimedAmount = claimedAmount;
    }

    public BigDecimal getCreditedAmount() {
        return creditedAmount;
    }

    public void setCreditedAmount(BigDecimal creditedAmount) {
        this.creditedAmount = creditedAmount;
    }

    public Status getStatus() {
        return status;
    }

    public void setStatus(Status status) {
        this.status = status;
    }

    public String getFaultDescription() {
        return faultDescription;
    }

    public void setFaultDescription(String faultDescription) {
        this.faultDescription = faultDescription;
    }

    public String getSupplierReference() {
        return supplierReference;
    }

    public void setSupplierReference(String supplierReference) {
        this.supplierReference = supplierReference;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    public LocalDate getPartFittedOn() {
        return partFittedOn;
    }

    public void setPartFittedOn(LocalDate partFittedOn) {
        this.partFittedOn = partFittedOn;
    }

    public Long getRaisedByUserId() {
        return raisedByUserId;
    }

    public void setRaisedByUserId(Long raisedByUserId) {
        this.raisedByUserId = raisedByUserId;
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

    public Instant getSettledAt() {
        return settledAt;
    }

    public void setSettledAt(Instant settledAt) {
        this.settledAt = settledAt;
    }
}
