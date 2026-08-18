package zw.co.clins.dto;

import zw.co.clins.entity.WorkOrderPriority;
import zw.co.clins.entity.WorkOrderType;

import java.time.LocalDate;

/** Partial update of a work order's planning fields (all optional). */
public record UpdateWorkOrderRequest(
        String description,
        WorkOrderPriority priority,
        WorkOrderType type,
        LocalDate dueDate,
        Long branchId) {
}
