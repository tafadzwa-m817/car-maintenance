package zw.co.clins.dto;

import jakarta.validation.constraints.NotNull;

/** Starts a job card on a work order from a checklist template. */
public record InspectionRequest(
        @NotNull Long workOrderId,
        @NotNull Long templateId,
        Integer mileage) {
}
