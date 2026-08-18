package zw.co.clins.dto;

import zw.co.clins.entity.Availability;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * Creates/updates an availability entry. {@code technicianUserId} is honoured
 * only for staff; a mechanic always books against their own id.
 */
public record AvailabilityRequest(
        Long technicianUserId,
        @NotNull LocalDate date,
        LocalTime startTime,
        LocalTime endTime,
        Availability.Status status,
        String note) {
}
