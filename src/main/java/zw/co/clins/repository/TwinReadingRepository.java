package zw.co.clins.repository;

import zw.co.clins.entity.TwinReading;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TwinReadingRepository extends JpaRepository<TwinReading, Long> {

    List<TwinReading> findByAssetTypeAndAssetIdOrderByRecordedAtDesc(String assetType, Long assetId);

    List<TwinReading> findByAssetTypeAndAssetIdAndMetricOrderByRecordedAtDesc(
            String assetType, Long assetId, String metric, Pageable pageable);
}
