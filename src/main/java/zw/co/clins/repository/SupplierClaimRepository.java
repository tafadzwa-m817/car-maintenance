package zw.co.clins.repository;

import zw.co.clins.entity.SupplierClaim;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SupplierClaimRepository extends JpaRepository<SupplierClaim, Long> {

    List<SupplierClaim> findBySupplierIdOrderByCreatedAtDesc(Long supplierId);

    List<SupplierClaim> findByStatusOrderByCreatedAtDesc(SupplierClaim.Status status);

    List<SupplierClaim> findAllByOrderByCreatedAtDesc();
}
