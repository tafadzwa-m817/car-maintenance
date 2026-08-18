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

import java.time.LocalDate;

/**
 * A recurring preventive-maintenance plan for one asset (vehicle or equipment).
 * When due, it spawns a PREVENTIVE work order. "Due" is evaluated against the
 * trigger: elapsed days, odometer delta, or run-hours delta since the last service.
 */
@Entity
@Table(name = "maintenance_schedules")
public class MaintenanceSchedule {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "vehicle_id")
    private Vehicle vehicle;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "equipment_id")
    private Equipment equipment;

    @Enumerated(EnumType.STRING)
    @Column(name = "trigger_type", nullable = false)
    private ScheduleTrigger trigger;

    /** Interval in the trigger's unit (days / distance / hours). */
    @Column(nullable = false)
    private double intervalValue;

    /** Description copied onto generated work orders. */
    @Column(length = 2000)
    private String taskDescription;

    private boolean active = true;

    // --- last-service anchors, updated when a work order is generated ---
    private LocalDate lastServiceDate;
    private Integer lastServiceMileage;
    private Double lastServiceRunHours;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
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

    public ScheduleTrigger getTrigger() {
        return trigger;
    }

    public void setTrigger(ScheduleTrigger trigger) {
        this.trigger = trigger;
    }

    public double getIntervalValue() {
        return intervalValue;
    }

    public void setIntervalValue(double intervalValue) {
        this.intervalValue = intervalValue;
    }

    public String getTaskDescription() {
        return taskDescription;
    }

    public void setTaskDescription(String taskDescription) {
        this.taskDescription = taskDescription;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public LocalDate getLastServiceDate() {
        return lastServiceDate;
    }

    public void setLastServiceDate(LocalDate lastServiceDate) {
        this.lastServiceDate = lastServiceDate;
    }

    public Integer getLastServiceMileage() {
        return lastServiceMileage;
    }

    public void setLastServiceMileage(Integer lastServiceMileage) {
        this.lastServiceMileage = lastServiceMileage;
    }

    public Double getLastServiceRunHours() {
        return lastServiceRunHours;
    }

    public void setLastServiceRunHours(Double lastServiceRunHours) {
        this.lastServiceRunHours = lastServiceRunHours;
    }
}
