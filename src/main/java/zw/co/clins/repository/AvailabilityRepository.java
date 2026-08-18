package zw.co.clins.repository;

import zw.co.clins.entity.Availability;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

public interface AvailabilityRepository extends JpaRepository<Availability, Long> {

    List<Availability> findByTechnicianUserIdOrderByDateAsc(Long technicianUserId);

    List<Availability> findByDateBetweenOrderByDateAsc(LocalDate from, LocalDate to);

    List<Availability> findByTechnicianUserIdAndDateBetweenOrderByDateAsc(
            Long technicianUserId, LocalDate from, LocalDate to);
}
