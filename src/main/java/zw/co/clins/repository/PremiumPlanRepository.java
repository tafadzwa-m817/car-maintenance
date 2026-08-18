package zw.co.clins.repository;

import zw.co.clins.entity.PremiumPlan;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PremiumPlanRepository extends JpaRepository<PremiumPlan, Long> {
    boolean existsByName(String name);
}
