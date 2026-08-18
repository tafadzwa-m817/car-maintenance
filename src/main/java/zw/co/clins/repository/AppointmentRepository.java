package zw.co.clins.repository;

import zw.co.clins.entity.Appointment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

public interface AppointmentRepository extends JpaRepository<Appointment, Long> {

    List<Appointment> findByCustomerUserIdOrderByScheduledDateDesc(Long customerUserId);

    List<Appointment> findByScheduledDateBetweenOrderByScheduledDateAscScheduledTimeAsc(
            LocalDate from, LocalDate to);

    List<Appointment> findByStatusOrderByScheduledDateAsc(Appointment.Status status);

    List<Appointment> findByScheduledDateAndStatusIn(LocalDate date, Collection<Appointment.Status> statuses);

    List<Appointment> findAllByOrderByScheduledDateDesc();
}
