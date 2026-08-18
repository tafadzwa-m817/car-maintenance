package zw.co.clins.dto;

import java.time.Instant;

/** A single chronological event in an asset's maintenance history. */
public record TimelineEvent(
        Instant at,
        String type,      // WORK_ORDER_CREATED | WORK_ORDER_COMPLETED
        Long workOrderId,
        String title,
        String status) {
}
