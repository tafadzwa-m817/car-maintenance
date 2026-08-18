package zw.co.clins.dto;

import java.time.LocalDate;
import java.time.LocalTime;

/** A unified calendar entry spanning work orders and technician availability. */
public record CalendarEvent(
        String kind,          // WORK_ORDER | AVAILABILITY
        Long id,
        String title,
        String detail,
        LocalDate date,
        LocalTime startTime,
        LocalTime endTime,
        String status,
        String assignee) {
}
