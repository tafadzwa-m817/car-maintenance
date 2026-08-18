package zw.co.clins.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

import java.time.Duration;
import java.time.Instant;

/**
 * A stretch of time a technician spent on a work order. Labour hours were
 * previously typed in from memory, which made costing and the SLA only as good
 * as someone's recollection; clocked entries are the measured version.
 */
@Entity
@Table(name = "time_entries", indexes = {
        @Index(name = "idx_time_entry_work_order", columnList = "workOrderId"),
        @Index(name = "idx_time_entry_tech", columnList = "technicianUserId")
})
public class TimeEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long workOrderId;

    @Column(nullable = false)
    private Long technicianUserId;

    private String technicianName;

    @Column(nullable = false)
    private Instant startedAt = Instant.now();

    /** Null while the technician is still clocked on. */
    private Instant endedAt;

    @Column(length = 500)
    private String note;

    public boolean isOpen() {
        return endedAt == null;
    }

    /** Elapsed hours, measured to the current moment while still running. */
    public double getHours() {
        Instant end = endedAt != null ? endedAt : Instant.now();
        return Duration.between(startedAt, end).toMinutes() / 60.0;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getWorkOrderId() {
        return workOrderId;
    }

    public void setWorkOrderId(Long workOrderId) {
        this.workOrderId = workOrderId;
    }

    public Long getTechnicianUserId() {
        return technicianUserId;
    }

    public void setTechnicianUserId(Long technicianUserId) {
        this.technicianUserId = technicianUserId;
    }

    public String getTechnicianName() {
        return technicianName;
    }

    public void setTechnicianName(String technicianName) {
        this.technicianName = technicianName;
    }

    public Instant getStartedAt() {
        return startedAt;
    }

    public void setStartedAt(Instant startedAt) {
        this.startedAt = startedAt;
    }

    public Instant getEndedAt() {
        return endedAt;
    }

    public void setEndedAt(Instant endedAt) {
        this.endedAt = endedAt;
    }

    public String getNote() {
        return note;
    }

    public void setNote(String note) {
        this.note = note;
    }
}
