package zw.co.clins.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

/**
 * A work order: the unit of maintenance work. It targets either a {@link Vehicle}
 * or a piece of {@link Equipment} (exactly one). Labour and consumed parts feed
 * downstream invoicing and reporting.
 */
@Entity
@Table(name = "maintenance_jobs")
public class MaintenanceJob {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Present when the work order targets a customer vehicle. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "vehicle_id")
    private Vehicle vehicle;

    /** Present when the work order targets a piece of shop/fleet equipment. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "equipment_id")
    private Equipment equipment;

    @Column(nullable = false, length = 2000)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private JobStatus status = JobStatus.REQUESTED;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private WorkOrderPriority priority = WorkOrderPriority.MEDIUM;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private WorkOrderType type = WorkOrderType.CORRECTIVE;

    /** Target completion date. */
    private LocalDate dueDate;

    /** Mechanic assigned to carry out the work; null until assigned. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "mechanic_id")
    private User mechanic;

    /** Notes added by the mechanic while working. */
    @Column(length = 2000)
    private String workNotes;

    private Double laborHours;

    /** Manual cost override; when null, invoicing derives cost from labour + parts. */
    private BigDecimal cost;

    /** The MaintenanceSchedule that generated this work order, if any. */
    private Long scheduleId;

    /** Workshop carrying out the work; defaults to the raiser's home branch. */
    private Long branchId;

    /** Set the first time the work order reaches COMPLETED; drives turnaround and SLA. */
    private Instant completedAt;

    /** Labour warranty expiry, set on completion from the configured warranty period. */
    private LocalDate warrantyUntilDate;

    /** Odometer reading at which the labour warranty lapses, when known. */
    private Integer warrantyUntilMileage;

    /** True when this job re-does work that was still under warranty. */
    @Column(nullable = false)
    private boolean warrantyClaim = false;

    @Column(nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    private Instant updatedAt;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Vehicle getVehicle() {
        return vehicle;
    }

    public void setVehicle(Vehicle vehicle) {
        this.vehicle = vehicle;
    }

    public Equipment getEquipment() {
        return equipment;
    }

    public void setEquipment(Equipment equipment) {
        this.equipment = equipment;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public JobStatus getStatus() {
        return status;
    }

    public void setStatus(JobStatus status) {
        this.status = status;
    }

    public WorkOrderPriority getPriority() {
        return priority;
    }

    public void setPriority(WorkOrderPriority priority) {
        this.priority = priority;
    }

    public WorkOrderType getType() {
        return type;
    }

    public void setType(WorkOrderType type) {
        this.type = type;
    }

    public LocalDate getDueDate() {
        return dueDate;
    }

    public void setDueDate(LocalDate dueDate) {
        this.dueDate = dueDate;
    }

    public User getMechanic() {
        return mechanic;
    }

    public void setMechanic(User mechanic) {
        this.mechanic = mechanic;
    }

    public String getWorkNotes() {
        return workNotes;
    }

    public void setWorkNotes(String workNotes) {
        this.workNotes = workNotes;
    }

    public Double getLaborHours() {
        return laborHours;
    }

    public void setLaborHours(Double laborHours) {
        this.laborHours = laborHours;
    }

    public BigDecimal getCost() {
        return cost;
    }

    public void setCost(BigDecimal cost) {
        this.cost = cost;
    }

    public Long getScheduleId() {
        return scheduleId;
    }

    public void setScheduleId(Long scheduleId) {
        this.scheduleId = scheduleId;
    }

    public Long getBranchId() {
        return branchId;
    }

    public void setBranchId(Long branchId) {
        this.branchId = branchId;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }

    public Instant getCompletedAt() {
        return completedAt;
    }

    public void setCompletedAt(Instant completedAt) {
        this.completedAt = completedAt;
    }

    public LocalDate getWarrantyUntilDate() {
        return warrantyUntilDate;
    }

    public void setWarrantyUntilDate(LocalDate warrantyUntilDate) {
        this.warrantyUntilDate = warrantyUntilDate;
    }

    public Integer getWarrantyUntilMileage() {
        return warrantyUntilMileage;
    }

    public void setWarrantyUntilMileage(Integer warrantyUntilMileage) {
        this.warrantyUntilMileage = warrantyUntilMileage;
    }

    public boolean isWarrantyClaim() {
        return warrantyClaim;
    }

    public void setWarrantyClaim(boolean warrantyClaim) {
        this.warrantyClaim = warrantyClaim;
    }

    /**
     * Whether the job met its promised date. Null while the job is still open or
     * when no due date was ever promised.
     */
    public Boolean getOnTime() {
        if (completedAt == null || dueDate == null) {
            return null;
        }
        LocalDate completedOn = completedAt.atZone(ZoneId.systemDefault()).toLocalDate();
        return !completedOn.isAfter(dueDate);
    }

    /** Hours from creation to completion, or null while still open. */
    public Double getTurnaroundHours() {
        if (completedAt == null) {
            return null;
        }
        return Duration.between(createdAt, completedAt).toMinutes() / 60.0;
    }

    /** True while the labour warranty on this completed job still runs. */
    public boolean isUnderLabourWarranty() {
        return warrantyUntilDate != null && !warrantyUntilDate.isBefore(LocalDate.now());
    }
}
