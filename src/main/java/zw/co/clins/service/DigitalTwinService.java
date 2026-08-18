package zw.co.clins.service;

import zw.co.clins.dto.TwinReadingRequest;
import zw.co.clins.dto.TwinSnapshot;
import zw.co.clins.entity.TwinReading;
import zw.co.clins.repository.TwinReadingRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class DigitalTwinService {

    private final TwinReadingRepository readingRepository;

    public DigitalTwinService(TwinReadingRepository readingRepository) {
        this.readingRepository = readingRepository;
    }

    @Transactional
    public TwinReading ingest(TwinReadingRequest request) {
        TwinReading r = new TwinReading();
        r.setAssetType(request.assetType().toUpperCase());
        r.setAssetId(request.assetId());
        r.setMetric(request.metric());
        r.setValue(request.value());
        r.setUnit(request.unit());
        r.setRecordedAt(request.recordedAt() != null ? request.recordedAt() : Instant.now());
        return readingRepository.save(r);
    }

    /** Current twin state: the newest reading for each distinct metric. */
    @Transactional(readOnly = true)
    public TwinSnapshot snapshot(String assetType, Long assetId) {
        String type = assetType.toUpperCase();
        List<TwinReading> readings = readingRepository
                .findByAssetTypeAndAssetIdOrderByRecordedAtDesc(type, assetId);

        Map<String, TwinSnapshot.MetricValue> metrics = new LinkedHashMap<>();
        for (TwinReading r : readings) {
            // readings are newest-first, so keep the first seen per metric
            metrics.computeIfAbsent(r.getMetric(),
                    k -> new TwinSnapshot.MetricValue(r.getValue(), r.getUnit(), r.getRecordedAt()));
        }
        return new TwinSnapshot(type, assetId, metrics);
    }

    @Transactional(readOnly = true)
    public List<TwinReading> history(String assetType, Long assetId, String metric, int limit) {
        return readingRepository.findByAssetTypeAndAssetIdAndMetricOrderByRecordedAtDesc(
                assetType.toUpperCase(), assetId, metric, PageRequest.of(0, limit));
    }
}
