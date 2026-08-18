package zw.co.clins.repository;

import zw.co.clins.entity.SparePart;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface SparePartRepository extends JpaRepository<SparePart, Long> {

    boolean existsByPartNumber(String partNumber);

    Optional<SparePart> findByPartNumberIgnoreCase(String partNumber);

    @Query("select p from SparePart p where p.quantityInStock <= p.reorderLevel")
    List<SparePart> findBelowReorderLevel();
}
