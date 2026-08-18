package zw.co.clins.dto;

import zw.co.clins.entity.WorkOrderPriority;
import zw.co.clins.entity.WorkOrderType;
import jakarta.validation.constraints.NotBlank;

import java.time.LocalDate;

/**
 * Creates a work order. Exactly one of {@code vehicleId} / {@code equipmentId}
 * must be supplied (validated in the service). Priority/type default when null.
 */
public record JobRequest(
        Long vehicleId,
        Long equipmentId,
        @NotBlank String description,
        WorkOrderPriority priority,
        WorkOrderType type,
        LocalDate dueDate,
        Long branchId) {
}
