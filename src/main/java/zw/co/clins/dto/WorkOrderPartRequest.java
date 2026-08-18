package zw.co.clins.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/** Adds a spare part to a work order; also issues the quantity from stock. */
public record WorkOrderPartRequest(
        @NotNull Long sparePartId,
        @NotNull @Min(1) Integer quantity) {
}
