package zw.co.clins.entity;

public enum WorkOrderType {
    /** Fix something that has broken or was reported faulty. */
    CORRECTIVE,
    /** Planned/preventive service, typically generated from a MaintenanceSchedule. */
    PREVENTIVE,
    /** Scheduled inspection. */
    INSPECTION
}
