package zw.co.clins.repository;

import zw.co.clins.entity.Supplier;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SupplierRepository extends JpaRepository<Supplier, Long> {

    boolean existsByName(String name);

    List<Supplier> findByActiveTrueOrderByNameAsc();
}
