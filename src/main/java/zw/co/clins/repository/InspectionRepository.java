package zw.co.clins.repository;

import zw.co.clins.entity.Inspection;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface InspectionRepository extends JpaRepository<Inspection, Long> {

    List<Inspection> findByWorkOrderIdOrderByCreatedAtDesc(Long workOrderId);

    List<Inspection> findAllByOrderByCreatedAtDesc();
}
