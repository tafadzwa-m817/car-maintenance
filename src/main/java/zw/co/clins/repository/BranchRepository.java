package zw.co.clins.repository;

import zw.co.clins.entity.Branch;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface BranchRepository extends JpaRepository<Branch, Long> {

    boolean existsByName(String name);

    List<Branch> findByActiveTrueOrderByNameAsc();
}
