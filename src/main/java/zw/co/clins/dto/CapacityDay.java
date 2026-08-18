package zw.co.clins.dto;

import java.time.LocalDate;

/**
 * One day on the capacity board: how much technician time exists against how much
 * is already committed, so overbooking is visible before it happens.
 */
public record CapacityDay(
        LocalDate date,
        int techniciansAvailable,
        int capacityMinutes,
        int bookedMinutes,
        int remainingMinutes,
        int appointmentCount,
        boolean overbooked) {
}
