package zw.co.clins.dto;

import zw.co.clins.entity.InventoryTransaction;
import jakarta.validation.constraints.NotNull;

/**
 * Records a stock movement. For RECEIVE/ISSUE, {@code quantity} is a positive
 * magnitude; for ADJUST it is a signed delta.
 */
public record StockMovementRequest(
        @NotNull InventoryTransaction.Type type,
        @NotNull Integer quantity,
        String reason,
        Long workOrderId) {
}
