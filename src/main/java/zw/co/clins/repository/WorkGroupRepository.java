package zw.co.clins.repository;

import zw.co.clins.entity.WorkGroup;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WorkGroupRepository extends JpaRepository<WorkGroup, Long> {
    boolean existsByName(String name);
}
