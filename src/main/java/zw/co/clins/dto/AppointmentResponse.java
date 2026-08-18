package zw.co.clins.dto;

import zw.co.clins.entity.Appointment;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;

public record AppointmentResponse(
        Long id,
        Long customerUserId,
        String customerName,
        Long vehicleId,
        String vehicleLabel,
        Long branchId,
        LocalDate scheduledDate,
        LocalTime scheduledTime,
        int durationMinutes,
        String description,
        Long servicePackageId,
        Appointment.Status status,
        Long assignedTechnicianUserId,
        String assignedTechnicianName,
        Long workOrderId,
        String staffNotes,
        Instant createdAt,
        Instant confirmedAt) {

    public static AppointmentResponse from(Appointment a, String customerName,
                                           String vehicleLabel, String technicianName) {
        return new AppointmentResponse(
                a.getId(), a.getCustomerUserId(), customerName, a.getVehicleId(), vehicleLabel,
                a.getBranchId(), a.getScheduledDate(), a.getScheduledTime(), a.getDurationMinutes(),
                a.getDescription(), a.getServicePackageId(), a.getStatus(),
                a.getAssignedTechnicianUserId(), technicianName, a.getWorkOrderId(),
                a.getStaffNotes(), a.getCreatedAt(), a.getConfirmedAt());
    }
}
