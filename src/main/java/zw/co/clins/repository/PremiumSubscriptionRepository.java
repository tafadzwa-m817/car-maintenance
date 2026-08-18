package zw.co.clins.repository;

import zw.co.clins.entity.PremiumSubscription;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PremiumSubscriptionRepository extends JpaRepository<PremiumSubscription, Long> {

    List<PremiumSubscription> findByCustomerUserId(Long customerUserId);

    List<PremiumSubscription> findByActiveTrue();
}
