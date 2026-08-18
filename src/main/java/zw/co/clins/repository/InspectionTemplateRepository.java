package zw.co.clins.repository;

import zw.co.clins.entity.InspectionTemplate;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface InspectionTemplateRepository extends JpaRepository<InspectionTemplate, Long> {

    boolean existsByName(String name);

    List<InspectionTemplate> findByActiveTrueOrderByNameAsc();
}
