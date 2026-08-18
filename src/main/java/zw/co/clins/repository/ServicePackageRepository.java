package zw.co.clins.repository;

import zw.co.clins.entity.ServicePackage;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ServicePackageRepository extends JpaRepository<ServicePackage, Long> {

    boolean existsByCode(String code);

    List<ServicePackage> findByActiveTrueOrderByNameAsc();
}
