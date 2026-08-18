package zw.co.clins.repository;

import zw.co.clins.entity.TimeEntry;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface TimeEntryRepository extends JpaRepository<TimeEntry, Long> {

    List<TimeEntry> findByWorkOrderIdOrderByStartedAtDesc(Long workOrderId);

    List<TimeEntry> findByTechnicianUserIdOrderByStartedAtDesc(Long technicianUserId);

    /** A technician may only be clocked on to one job at a time. */
    Optional<TimeEntry> findFirstByTechnicianUserIdAndEndedAtIsNull(Long technicianUserId);

    List<TimeEntry> findByEndedAtIsNull();

    List<TimeEntry> findByStartedAtBetweenOrderByStartedAtDesc(Instant from, Instant to);
}
