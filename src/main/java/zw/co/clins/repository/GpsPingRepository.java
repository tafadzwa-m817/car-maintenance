package zw.co.clins.repository;

import zw.co.clins.entity.GpsPing;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface GpsPingRepository extends JpaRepository<GpsPing, Long> {

    List<GpsPing> findByVehicleIdOrderByRecordedAtDesc(Long vehicleId, Pageable pageable);

    Optional<GpsPing> findFirstByVehicleIdOrderByRecordedAtDesc(Long vehicleId);
}
