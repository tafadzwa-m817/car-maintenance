package zw.co.clins.dto;

import zw.co.clins.entity.TimeEntry;

import java.time.Instant;

public record TimeEntryResponse(
        Long id,
        Long workOrderId,
        Long technicianUserId,
        String technicianName,
        Instant startedAt,
        Instant endedAt,
        boolean open,
        double hours,
        String note) {

    public static TimeEntryResponse from(TimeEntry t) {
        return new TimeEntryResponse(t.getId(), t.getWorkOrderId(), t.getTechnicianUserId(),
                t.getTechnicianName(), t.getStartedAt(), t.getEndedAt(), t.isOpen(),
                Math.round(t.getHours() * 100.0) / 100.0, t.getNote());
    }
}
