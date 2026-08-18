package zw.co.clins.dto;

import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * A booking request. A customer supplies their own vehicle and a preferred slot;
 * staff may additionally set the branch and technician when booking on someone's
 * behalf.
 */
public record AppointmentRequest(
        Long customerUserId,
        Long vehicleId,
        Long branchId,
        @NotNull @Future LocalDate scheduledDate,
        LocalTime scheduledTime,
        @Positive Integer durationMinutes,
        @NotBlank String description,
        Long servicePackageId) {
}
