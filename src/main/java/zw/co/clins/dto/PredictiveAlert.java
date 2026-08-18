package zw.co.clins.dto;

/** A forward-looking maintenance/stock alert produced by the rules engine. */
public record PredictiveAlert(
        String category,   // SCHEDULE | STOCK | EQUIPMENT
        String severity,   // INFO | WARNING | CRITICAL
        String assetType,  // VEHICLE | EQUIPMENT | PART | null
        Long assetId,
        String assetLabel,
        Long scheduleId,
        String message,
        Double percentOfInterval) {
}
