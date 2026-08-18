package zw.co.clins.dto;

import zw.co.clins.entity.JobStatus;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

/** Used by a mechanic (or manager) to advance a job and record work details. */
public record StatusUpdateRequest(
        @NotNull JobStatus status,
        String workNotes,
        Double laborHours,
        BigDecimal cost) {
}
