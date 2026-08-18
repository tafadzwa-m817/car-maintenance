package zw.co.clins.dto;

import java.time.Instant;
import java.util.Map;

/** Current state of a digital twin: the latest value of each reported metric. */
public record TwinSnapshot(
        String assetType,
        Long assetId,
        Map<String, MetricValue> metrics) {

    public record MetricValue(double value, String unit, Instant recordedAt) {
    }
}
