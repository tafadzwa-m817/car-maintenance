package zw.co.clins.service;

import zw.co.clins.dto.AppointmentRequest;
import zw.co.clins.dto.AppointmentResponse;
import zw.co.clins.dto.CapacityDay;
import zw.co.clins.entity.Appointment;
import zw.co.clins.entity.Availability;
import zw.co.clins.entity.JobStatus;
import zw.co.clins.entity.MaintenanceJob;
import zw.co.clins.entity.Notification;
import zw.co.clins.entity.Role;
import zw.co.clins.entity.User;
import zw.co.clins.entity.Vehicle;
import zw.co.clins.entity.WorkOrderType;
import zw.co.clins.exception.BadRequestException;
import zw.co.clins.exception.ResourceNotFoundException;
import zw.co.clins.repository.AppointmentRepository;
import zw.co.clins.repository.AvailabilityRepository;
import zw.co.clins.repository.MaintenanceJobRepository;
import zw.co.clins.repository.UserRepository;
import zw.co.clins.repository.VehicleRepository;
import zw.co.clins.security.SecurityUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Booking and the capacity board.
 *
 * <p>A request is just a request: nothing reaches the shop floor until staff
 * confirm it, at which point a work order is raised. Capacity is derived from
 * technician availability rather than a separate calendar, so the two can't
 * disagree.
 */
@Service
public class AppointmentService {

    private final AppointmentRepository appointmentRepository;
    private final AvailabilityRepository availabilityRepository;
    private final VehicleRepository vehicleRepository;
    private final UserRepository userRepository;
    private final MaintenanceJobRepository jobRepository;
    private final NotificationService notificationService;
    private final AuditService auditService;
    private final int workingMinutesPerDay;

    public AppointmentService(AppointmentRepository appointmentRepository,
                              AvailabilityRepository availabilityRepository,
                              VehicleRepository vehicleRepository,
                              UserRepository userRepository,
                              MaintenanceJobRepository jobRepository,
                              NotificationService notificationService,
                              AuditService auditService,
                              @Value("${app.scheduling.working-minutes-per-day:480}") int workingMinutesPerDay) {
        this.appointmentRepository = appointmentRepository;
        this.availabilityRepository = availabilityRepository;
        this.vehicleRepository = vehicleRepository;
        this.userRepository = userRepository;
        this.jobRepository = jobRepository;
        this.notificationService = notificationService;
        this.auditService = auditService;
        this.workingMinutesPerDay = workingMinutesPerDay;
    }

    /** Staff see the whole diary; a customer sees only their own bookings. */
    @Transactional(readOnly = true)
    public List<AppointmentResponse> list(LocalDate from, LocalDate to) {
        List<Appointment> appointments;

        if (!SecurityUtils.isStaffOverseer()) {
            appointments = appointmentRepository
                    .findByCustomerUserIdOrderByScheduledDateDesc(SecurityUtils.currentUserId());
        } else if (from != null && to != null) {
            appointments = appointmentRepository
                    .findByScheduledDateBetweenOrderByScheduledDateAscScheduledTimeAsc(from, to);
        } else {
            appointments = appointmentRepository.findAllByOrderByScheduledDateDesc();
        }
        return appointments.stream().map(this::describe).toList();
    }

    @Transactional(readOnly = true)
    public AppointmentResponse get(Long id) {
        return describe(findAccessible(id));
    }

    /**
     * Books a slot. A customer may only book for themselves and their own vehicle;
     * staff may book on anyone's behalf.
     */
    @Transactional
    public AppointmentResponse request(AppointmentRequest request) {
        boolean staff = SecurityUtils.isStaffOverseer();
        Long customerId = staff && request.customerUserId() != null
                ? request.customerUserId()
                : SecurityUtils.currentUserId();

        Appointment appointment = new Appointment();
        appointment.setCustomerUserId(customerId);
        appointment.setScheduledDate(request.scheduledDate());
        appointment.setScheduledTime(request.scheduledTime());
        appointment.setDurationMinutes(request.durationMinutes() != null ? request.durationMinutes() : 60);
        appointment.setDescription(request.description());
        appointment.setServicePackageId(request.servicePackageId());
        appointment.setBranchId(request.branchId());

        if (request.vehicleId() != null) {
            Vehicle vehicle = vehicleRepository.findById(request.vehicleId())
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Vehicle not found: " + request.vehicleId()));
            if (!staff && !vehicle.getOwner().getId().equals(customerId)) {
                throw new AccessDeniedException("You can only book service for your own vehicles");
            }
            appointment.setVehicleId(vehicle.getId());
        }

        Appointment saved = appointmentRepository.save(appointment);

        notifyStaff("New booking request",
                "A booking has been requested for " + saved.getScheduledDate() + ": "
                        + saved.getDescription(), saved.getId());

        auditService.record("APPOINTMENT_REQUESTED", "Appointment", saved.getId(),
                saved.getScheduledDate() + " for customer " + customerId);
        return describe(saved);
    }

    /**
     * Confirms a booking and raises the work order for it. This is the single
     * point where a request becomes work, so the two can never drift apart.
     */
    @Transactional
    public AppointmentResponse confirm(Long id, Long technicianUserId, String staffNotes) {
        Appointment appointment = find(id);

        if (appointment.getStatus() != Appointment.Status.REQUESTED) {
            throw new BadRequestException("Only a REQUESTED booking can be confirmed");
        }

        appointment.setStatus(Appointment.Status.CONFIRMED);
        appointment.setConfirmedAt(Instant.now());
        appointment.setStaffNotes(staffNotes);
        appointment.setAssignedTechnicianUserId(technicianUserId);

        if (appointment.getVehicleId() != null) {
            Vehicle vehicle = vehicleRepository.findById(appointment.getVehicleId())
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Vehicle not found: " + appointment.getVehicleId()));

            MaintenanceJob job = new MaintenanceJob();
            job.setVehicle(vehicle);
            job.setDescription(appointment.getDescription()
                    + " (booking #" + appointment.getId() + ")");
            job.setStatus(JobStatus.REQUESTED);
            job.setType(WorkOrderType.CORRECTIVE);
            job.setDueDate(appointment.getScheduledDate());
            job.setBranchId(appointment.getBranchId());

            if (technicianUserId != null) {
                User technician = userRepository.findById(technicianUserId)
                        .orElseThrow(() -> new ResourceNotFoundException(
                                "User not found: " + technicianUserId));
                if (!technician.getRoles().contains(Role.MECHANIC)) {
                    throw new BadRequestException("Assigned user is not a mechanic");
                }
                job.setMechanic(technician);
                job.setStatus(JobStatus.ASSIGNED);
            }

            MaintenanceJob savedJob = jobRepository.save(job);
            appointment.setWorkOrderId(savedJob.getId());
        }

        Appointment saved = appointmentRepository.save(appointment);

        notificationService.notify(saved.getCustomerUserId(), Notification.Type.SCHEDULE,
                "Booking confirmed",
                "Your booking on " + saved.getScheduledDate()
                        + (saved.getScheduledTime() != null ? " at " + saved.getScheduledTime() : "")
                        + " is confirmed.",
                saved.getId());

        auditService.record("APPOINTMENT_CONFIRMED", "Appointment", saved.getId(),
                saved.getWorkOrderId() != null
                        ? "raised work order #" + saved.getWorkOrderId()
                        : "no vehicle on the booking, no work order raised");
        return describe(saved);
    }

    @Transactional
    public AppointmentResponse cancel(Long id, String reason) {
        Appointment appointment = findAccessible(id);

        if (!appointment.isActive()) {
            throw new BadRequestException("This booking is already " + appointment.getStatus());
        }
        appointment.setStatus(Appointment.Status.CANCELLED);
        appointment.setStaffNotes(reason);
        Appointment saved = appointmentRepository.save(appointment);

        auditService.record("APPOINTMENT_CANCELLED", "Appointment", id,
                reason != null ? "reason: " + reason : "no reason given");
        return describe(saved);
    }

    @Transactional
    public AppointmentResponse setStatus(Long id, Appointment.Status status) {
        Appointment appointment = find(id);
        Appointment.Status previous = appointment.getStatus();
        appointment.setStatus(status);
        Appointment saved = appointmentRepository.save(appointment);

        auditService.record("APPOINTMENT_STATUS_CHANGED", "Appointment", id, previous + " -> " + status);
        return describe(saved);
    }

    /**
     * The capacity board: for each day, how much technician time exists against
     * how much is committed. Availability drives the numerator, so time off shows
     * up as reduced capacity without anyone maintaining a second calendar.
     */
    @Transactional(readOnly = true)
    public List<CapacityDay> capacity(LocalDate from, LocalDate to) {
        if (to.isBefore(from)) {
            throw new BadRequestException("The end date is before the start date");
        }

        List<Availability> availability = availabilityRepository.findByDateBetweenOrderByDateAsc(from, to);
        long mechanicCount = userRepository.findByRolesContaining(Role.MECHANIC).size();

        List<CapacityDay> days = new ArrayList<>();
        for (LocalDate date = from; !date.isAfter(to); date = date.plusDays(1)) {
            final LocalDate day = date;

            // Anyone explicitly unavailable is removed from the day's headcount.
            Set<Long> unavailable = new LinkedHashSet<>();
            for (Availability entry : availability) {
                if (entry.getDate().equals(day)
                        && entry.getStatus() != Availability.Status.AVAILABLE
                        && entry.getStatus() != Availability.Status.ON_CALL) {
                    unavailable.add(entry.getTechnicianUserId());
                }
            }
            int techniciansAvailable = (int) Math.max(mechanicCount - unavailable.size(), 0);
            int capacityMinutes = techniciansAvailable * workingMinutesPerDay;

            List<Appointment> booked = appointmentRepository.findByScheduledDateAndStatusIn(
                    day, List.of(Appointment.Status.REQUESTED, Appointment.Status.CONFIRMED));
            int bookedMinutes = booked.stream().mapToInt(Appointment::getDurationMinutes).sum();

            days.add(new CapacityDay(day, techniciansAvailable, capacityMinutes, bookedMinutes,
                    Math.max(capacityMinutes - bookedMinutes, 0), booked.size(),
                    bookedMinutes > capacityMinutes));
        }
        return days;
    }

    // --- helpers ------------------------------------------------------------

    private AppointmentResponse describe(Appointment a) {
        String customerName = userRepository.findById(a.getCustomerUserId())
                .map(User::getFullName).orElse(null);

        String vehicleLabel = a.getVehicleId() == null ? null
                : vehicleRepository.findById(a.getVehicleId())
                .map(v -> v.getYear() + " " + v.getMake() + " " + v.getModel()
                        + " (" + v.getLicensePlate() + ")")
                .orElse(null);

        String technicianName = a.getAssignedTechnicianUserId() == null ? null
                : userRepository.findById(a.getAssignedTechnicianUserId())
                .map(User::getFullName).orElse(null);

        return AppointmentResponse.from(a, customerName, vehicleLabel, technicianName);
    }

    private void notifyStaff(String title, String message, Long appointmentId) {
        Set<Long> recipients = new LinkedHashSet<>();
        for (Role role : List.of(Role.MANAGER, Role.ADMIN)) {
            userRepository.findByRolesContaining(role).forEach(u -> recipients.add(u.getId()));
        }
        recipients.forEach(userId -> notificationService.notify(userId, Notification.Type.SCHEDULE,
                title, message, appointmentId));
    }

    private Appointment find(Long id) {
        return appointmentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found: " + id));
    }

    private Appointment findAccessible(Long id) {
        Appointment appointment = find(id);
        if (!SecurityUtils.isStaffOverseer()
                && !appointment.getCustomerUserId().equals(SecurityUtils.currentUserId())) {
            throw new AccessDeniedException("This booking is not associated with your account");
        }
        return appointment;
    }
}
