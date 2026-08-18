package zw.co.clins.repository;

import zw.co.clins.entity.TechnicianProfile;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface TechnicianProfileRepository extends JpaRepository<TechnicianProfile, Long> {
    Optional<TechnicianProfile> findByUserId(Long userId);
}
