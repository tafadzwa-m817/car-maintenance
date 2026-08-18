package zw.co.clins.service;

import zw.co.clins.dto.ClockRequest;
import zw.co.clins.dto.TimeEntryResponse;
import zw.co.clins.entity.JobStatus;
import zw.co.clins.entity.MaintenanceJob;
import zw.co.clins.entity.TimeEntry;
import zw.co.clins.exception.BadRequestException;
import zw.co.clins.exception.ResourceNotFoundException;
import zw.co.clins.repository.MaintenanceJobRepository;
import zw.co.clins.repository.TimeEntryRepository;
import zw.co.clins.security.SecurityUtils;
import zw.co.clins.security.UserPrincipal;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Clocking on and off a work order. A technician can only be on one job at a
 * time — starting another closes the first — so the totals can never double-count
 * a period, however forgetful the clocking-off is.
 */
@Service
public class TimeClockService {

    private final TimeEntryRepository timeEntryRepository;
    private final MaintenanceJobRepository jobRepository;
    private final AuditService auditService;

    public TimeClockService(TimeEntryRepository timeEntryRepository,
                            MaintenanceJobRepository jobRepository,
                            AuditService auditService) {
        this.timeEntryRepository = timeEntryRepository;
        this.jobRepository = jobRepository;
        this.auditService = auditService;
    }

    @Transactional
    public TimeEntryResponse clockIn(ClockRequest request) {
        UserPrincipal principal = SecurityUtils.currentPrincipal();
        MaintenanceJob job = requireAccessible(request.workOrderId());

        if (job.getStatus() == JobStatus.COMPLETED || job.getStatus() == JobStatus.CANCELLED) {
            throw new BadRequestException("Work order #" + job.getId() + " is " + job.getStatus());
        }

        // Close anything already running, so two open entries never overlap.
        timeEntryRepository.findFirstByTechnicianUserIdAndEndedAtIsNull(principal.getId())
                .ifPresent(open -> {
                    open.setEndedAt(Instant.now());
                    timeEntryRepository.save(open);
                    auditService.record("TIME_CLOCK_AUTO_STOP", "WorkOrder", open.getWorkOrderId(),
                            "closed automatically when clocking on to #" + request.workOrderId());
                });

        TimeEntry entry = new TimeEntry();
        entry.setWorkOrderId(job.getId());
        entry.setTechnicianUserId(principal.getId());
        entry.setTechnicianName(principal.getUser().getFullName());
        entry.setNote(request.note());
        TimeEntry saved = timeEntryRepository.save(entry);

        // Starting work is the natural moment for the job to become IN_PROGRESS.
        if (job.getStatus() == JobStatus.ASSIGNED || job.getStatus() == JobStatus.REQUESTED) {
            job.setStatus(JobStatus.IN_PROGRESS);
            job.setUpdatedAt(Instant.now());
            jobRepository.save(job);
        }

        auditService.record("TIME_CLOCK_IN", "WorkOrder", job.getId(), principal.getUsername());
        return TimeEntryResponse.from(saved);
    }

    @Transactional
    public TimeEntryResponse clockOut(String note) {
        UserPrincipal principal = SecurityUtils.currentPrincipal();

        TimeEntry open = timeEntryRepository
                .findFirstByTechnicianUserIdAndEndedAtIsNull(principal.getId())
                .orElseThrow(() -> new BadRequestException("You are not clocked on to anything"));

        open.setEndedAt(Instant.now());
        if (note != null && !note.isBlank()) {
            open.setNote(note);
        }
        TimeEntry saved = timeEntryRepository.save(open);

        auditService.record("TIME_CLOCK_OUT", "WorkOrder", open.getWorkOrderId(),
                principal.getUsername() + " after " + String.format("%.2f", saved.getHours()) + "h");
        return TimeEntryResponse.from(saved);
    }

    /** What the caller is currently clocked on to, if anything. */
    @Transactional(readOnly = true)
    public Optional<TimeEntryResponse> current() {
        return timeEntryRepository
                .findFirstByTechnicianUserIdAndEndedAtIsNull(SecurityUtils.currentUserId())
                .map(TimeEntryResponse::from);
    }

    @Transactional(readOnly = true)
    public List<TimeEntryResponse> forWorkOrder(Long workOrderId) {
        requireAccessible(workOrderId);
        return timeEntryRepository.findByWorkOrderIdOrderByStartedAtDesc(workOrderId)
                .stream().map(TimeEntryResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<TimeEntryResponse> mine() {
        return timeEntryRepository.findByTechnicianUserIdOrderByStartedAtDesc(SecurityUtils.currentUserId())
                .stream().map(TimeEntryResponse::from).toList();
    }

    /** Everyone currently on the clock. Staff view of who is working on what. */
    @Transactional(readOnly = true)
    public List<TimeEntryResponse> openEntries() {
        return timeEntryRepository.findByEndedAtIsNull().stream()
                .map(TimeEntryResponse::from).toList();
    }

    /** Closed, measured hours on a work order. Used when invoicing labour. */
    @Transactional(readOnly = true)
    public double clockedHours(Long workOrderId) {
        return round(timeEntryRepository.findByWorkOrderIdOrderByStartedAtDesc(workOrderId).stream()
                .filter(entry -> !entry.isOpen())
                .mapToDouble(TimeEntry::getHours)
                .sum());
    }

    private double round(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    /** Staff may clock anyone's job; a mechanic only the jobs assigned to them. */
    private MaintenanceJob requireAccessible(Long workOrderId) {
        MaintenanceJob job = jobRepository.findById(workOrderId)
                .orElseThrow(() -> new ResourceNotFoundException("Work order not found: " + workOrderId));

        if (SecurityUtils.isStaffOverseer()) {
            return job;
        }
        if (job.getMechanic() == null
                || !job.getMechanic().getId().equals(SecurityUtils.currentUserId())) {
            throw new AccessDeniedException("You are not assigned to this job");
        }
        return job;
    }
}
