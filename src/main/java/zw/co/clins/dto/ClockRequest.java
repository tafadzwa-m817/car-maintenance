package zw.co.clins.dto;

import jakarta.validation.constraints.NotNull;

/** Starts the clock on a work order. */
public record ClockRequest(
        @NotNull Long workOrderId,
        String note) {
}
