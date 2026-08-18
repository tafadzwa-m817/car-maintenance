package zw.co.clins.dto;

import zw.co.clins.entity.InspectionOutcome;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.List;

/** Records verdicts against the checks on a job card. */
public record InspectionResultRequest(
        @NotEmpty @Valid List<Entry> results,
        String summary) {

    public record Entry(
            @NotNull Long resultId,
            @NotNull InspectionOutcome outcome,
            String note,
            String recommendedAction,
            BigDecimal suggestedLabourHours) {
    }
}
