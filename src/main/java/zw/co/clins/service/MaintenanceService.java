package zw.co.clins.service;

import zw.co.clins.dto.AssignMechanicRequest;
import zw.co.clins.dto.JobRequest;
import zw.co.clins.dto.JobResponse;
import zw.co.clins.dto.PageResponse;
import zw.co.clins.dto.StatusUpdateRequest;
import zw.co.clins.dto.UpdateWorkOrderRequest;
import zw.co.clins.dto.WorkOrderPartRequest;
import zw.co.clins.entity.Equipment;
import zw.co.clins.entity.JobStatus;
import zw.co.clins.entity.Notification;
import zw.co.clins.entity.MaintenanceJob;
import zw.co.clins.entity.Role;
import zw.co.clins.entity.SparePart;
import zw.co.clins.entity.TimeEntry;
import zw.co.clins.entity.User;
import zw.co.clins.entity.Vehicle;
import zw.co.clins.entity.WorkOrderPart;
import zw.co.clins.dto.StockMovementRequest;
import zw.co.clins.entity.InventoryTransaction;
import zw.co.clins.exception.BadRequestException;
import zw.co.clins.exception.ResourceNotFoundException;
import zw.co.clins.repository.EquipmentRepository;
import zw.co.clins.repository.MaintenanceJobRepository;
import zw.co.clins.repository.SparePartRepository;
import zw.co.clins.repository.TimeEntryRepository;
import zw.co.clins.repository.UserRepository;
import zw.co.clins.repository.VehicleRepository;
import zw.co.clins.repository.WorkOrderPartRepository;
import zw.co.clins.security.SecurityUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

@Service
public class MaintenanceService {

    private final MaintenanceJobRepository jobRepository;
    private final VehicleRepository vehicleRepository;
    private final EquipmentRepository equipmentRepository;
    private final UserRepository userRepository;
    private final SparePartRepository sparePartRepository;
    private final WorkOrderPartRepository workOrderPartRepository;
    private final TimeEntryRepository timeEntryRepository;
    private final SparePartService sparePartService;
    private final NotificationService notificationService;
    private final AuditService auditService;
    private final int labourWarrantyMonths;
    private final int labourWarrantyMileage;

    public MaintenanceService(MaintenanceJobRepository jobRepository,
                              VehicleRepository vehicleRepository,
                              EquipmentRepository equipmentRepository,
                              UserRepository userRepository,
                              SparePartRepository sparePartRepository,
                              WorkOrderPartRepository workOrderPartRepository,
                              TimeEntryRepository timeEntryRepository,
                              SparePartService sparePartService,
                              NotificationService notificationService,
                              AuditService auditService,
                              @Value("${app.warranty.labour-months:3}") int labourWarrantyMonths,
                              @Value("${app.warranty.labour-mileage:5000}") int labourWarrantyMileage) {
        this.jobRepository = jobRepository;
        this.vehicleRepository = vehicleRepository;
        this.equipmentRepository = equipmentRepository;
        this.userRepository = userRepository;
        this.sparePartRepository = sparePartRepository;
        this.workOrderPartRepository = workOrderPartRepository;
        this.timeEntryRepository = timeEntryRepository;
        this.sparePartService = sparePartService;
        this.notificationService = notificationService;
        this.auditService = auditService;
        this.labourWarrantyMonths = labourWarrantyMonths;
        this.labourWarrantyMileage = labourWarrantyMileage;
    }

    /**
     * Returns the work orders the caller may see:
     * ADMIN/MANAGER -> all; MECHANIC -> jobs assigned to them;
     * CUSTOMER -> jobs on their own vehicles.
     */
    @Transactional(readOnly = true)
    public List<JobResponse> listVisibleJobs() {
        List<MaintenanceJob> jobs;
        if (SecurityUtils.isStaffOverseer()) {
            jobs = jobRepository.findAll();
        } else if (SecurityUtils.hasRole(Role.MECHANIC)) {
            jobs = jobRepository.findByMechanicId(SecurityUtils.currentUserId());
        } else {
            jobs = jobRepository.findByVehicleOwnerId(SecurityUtils.currentUserId());
        }
        return jobs.stream().map(JobResponse::from).toList();
    }

    /**
     * Paged, filtered work orders. The caller's role decides which facets are
     * forced: a mechanic is pinned to their own assignments and a customer to their
     * own vehicles, so page parameters can never widen visibility.
     */
    @Transactional(readOnly = true)
    public PageResponse<JobResponse> search(JobStatus status, Long mechanicId, Long vehicleId,
                                            Long branchId, String q, int page, int size) {
        Long scopedMechanicId = mechanicId;
        Long scopedOwnerId = null;

        if (!SecurityUtils.isStaffOverseer()) {
            if (SecurityUtils.hasRole(Role.MECHANIC)) {
                scopedMechanicId = SecurityUtils.currentUserId();
            } else {
                scopedOwnerId = SecurityUtils.currentUserId();
            }
        }

        Page<MaintenanceJob> result = jobRepository.search(
                status, scopedMechanicId, vehicleId, scopedOwnerId, branchId,
                (q == null || q.isBlank()) ? null : q.trim(),
                PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 200)));

        return PageResponse.of(result, job ->
                JobResponse.from(job, workOrderPartRepository.findByWorkOrderId(job.getId())));
    }

    @Transactional(readOnly = true)
    public JobResponse getJob(Long id) {
        MaintenanceJob job = findVisible(id);
        return JobResponse.from(job, workOrderPartRepository.findByWorkOrderId(id), clockedHours(id));
    }

    /** Measured labour from closed time-clock entries on this work order. */
    private Double clockedHours(Long workOrderId) {
        double hours = timeEntryRepository.findByWorkOrderIdOrderByStartedAtDesc(workOrderId).stream()
                .filter(entry -> !entry.isOpen())
                .mapToDouble(TimeEntry::getHours)
                .sum();
        return Math.round(hours * 100.0) / 100.0;
    }

    /** Create a work order against a vehicle (customer or staff) or equipment (staff only). */
    @Transactional
    public JobResponse createRequest(JobRequest request) {
        boolean hasVehicle = request.vehicleId() != null;
        boolean hasEquipment = request.equipmentId() != null;
        if (hasVehicle == hasEquipment) {
            throw new BadRequestException("Provide exactly one of vehicleId or equipmentId");
        }

        MaintenanceJob job = new MaintenanceJob();

        if (hasVehicle) {
            Vehicle vehicle = vehicleRepository.findById(request.vehicleId())
                    .orElseThrow(() -> new ResourceNotFoundException("Vehicle not found: " + request.vehicleId()));
            if (!SecurityUtils.isStaffOverseer()
                    && !vehicle.getOwner().getId().equals(SecurityUtils.currentUserId())) {
                throw new AccessDeniedException("You can only request service for your own vehicles");
            }
            job.setVehicle(vehicle);
        } else {
            if (!SecurityUtils.isStaffOverseer()) {
                throw new AccessDeniedException("Only staff may raise equipment work orders");
            }
            Equipment equipment = equipmentRepository.findById(request.equipmentId())
                    .orElseThrow(() -> new ResourceNotFoundException("Equipment not found: " + request.equipmentId()));
            job.setEquipment(equipment);
        }

        job.setDescription(request.description());
        job.setStatus(JobStatus.REQUESTED);
        if (request.priority() != null) {
            job.setPriority(request.priority());
        }
        if (request.type() != null) {
            job.setType(request.type());
        }
        job.setDueDate(request.dueDate());
        // Default to the raiser's home branch; staff may target another explicitly.
        job.setBranchId(request.branchId() != null
                ? request.branchId()
                : SecurityUtils.currentPrincipal().getUser().getBranchId());
        return JobResponse.from(jobRepository.save(job));
    }

    /** Update planning fields (description/priority/type/due date). Staff only. */
    @Transactional
    public JobResponse updateWorkOrder(Long id, UpdateWorkOrderRequest request) {
        MaintenanceJob job = jobRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Job not found: " + id));
        if (request.description() != null) {
            job.setDescription(request.description());
        }
        if (request.priority() != null) {
            job.setPriority(request.priority());
        }
        if (request.type() != null) {
            job.setType(request.type());
        }
        if (request.dueDate() != null) {
            job.setDueDate(request.dueDate());
        }
        if (request.branchId() != null) {
            job.setBranchId(request.branchId());
        }
        job.setUpdatedAt(Instant.now());
        return JobResponse.from(jobRepository.save(job));
    }

    /** MANAGER/ADMIN assigns a mechanic and moves the job to ASSIGNED. */
    @Transactional
    public JobResponse assignMechanic(Long jobId, AssignMechanicRequest request) {
        MaintenanceJob job = jobRepository.findById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("Job not found: " + jobId));

        User mechanic = userRepository.findById(request.mechanicId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + request.mechanicId()));

        if (!mechanic.getRoles().contains(Role.MECHANIC)) {
            throw new BadRequestException("Assigned user is not a mechanic");
        }

        job.setMechanic(mechanic);
        if (job.getStatus() == JobStatus.REQUESTED) {
            job.setStatus(JobStatus.ASSIGNED);
        }
        job.setUpdatedAt(Instant.now());
        jobRepository.save(job);

        auditService.record("WORK_ORDER_ASSIGNED", "WorkOrder", job.getId(),
                "assigned to " + mechanic.getUsername());

        notificationService.notify(mechanic.getId(), Notification.Type.WORK_ORDER,
                "New job assigned",
                "You have been assigned work order #" + job.getId() + ": " + job.getDescription(),
                job.getId());

        return JobResponse.from(job);
    }

    /**
     * Advances status and records notes / labour / cost. A MECHANIC may only
     * update jobs assigned to them; ADMIN/MANAGER may update any job.
     */
    @Transactional
    public JobResponse updateStatus(Long jobId, StatusUpdateRequest request) {
        MaintenanceJob job = requireWorkPermission(jobId);

        JobStatus previous = job.getStatus();
        job.setStatus(request.status());
        if (request.workNotes() != null) {
            job.setWorkNotes(request.workNotes());
        }
        if (request.laborHours() != null) {
            job.setLaborHours(request.laborHours());
        }
        if (request.cost() != null) {
            job.setCost(request.cost());
        }
        job.setUpdatedAt(Instant.now());

        // The first transition into COMPLETED stamps the job and starts warranty.
        if (request.status() == JobStatus.COMPLETED && job.getCompletedAt() == null) {
            completeJob(job);
        }

        jobRepository.save(job);

        auditService.record("WORK_ORDER_STATUS_CHANGED", "WorkOrder", job.getId(),
                previous + " -> " + job.getStatus());

        // Notify the vehicle owner (if this is a customer vehicle) of the status change.
        if (job.getVehicle() != null && job.getVehicle().getOwner() != null) {
            notificationService.notify(job.getVehicle().getOwner().getId(), Notification.Type.WORK_ORDER,
                    "Work order updated",
                    "Work order #" + job.getId() + " is now " + job.getStatus(),
                    job.getId());
        }

        return JobResponse.from(job, workOrderPartRepository.findByWorkOrderId(jobId), clockedHours(jobId));
    }

    /**
     * Stamps completion and opens the warranty window: labour is covered for the
     * configured months (and mileage, when the vehicle's odometer is known), and
     * each fitted part is covered for its own period from today.
     */
    private void completeJob(MaintenanceJob job) {
        LocalDate today = LocalDate.now();
        job.setCompletedAt(Instant.now());

        // Close anything still running, then prefer measured time over a typed
        // figure that was never entered.
        List<TimeEntry> running = timeEntryRepository.findByWorkOrderIdOrderByStartedAtDesc(job.getId())
                .stream().filter(TimeEntry::isOpen).toList();
        running.forEach(entry -> entry.setEndedAt(Instant.now()));
        timeEntryRepository.saveAll(running);

        if (job.getLaborHours() == null) {
            Double measured = clockedHours(job.getId());
            if (measured != null && measured > 0) {
                job.setLaborHours(measured);
            }
        }
        job.setWarrantyUntilDate(today.plusMonths(labourWarrantyMonths));

        if (job.getVehicle() != null && job.getVehicle().getMileage() != null) {
            job.setWarrantyUntilMileage(job.getVehicle().getMileage() + labourWarrantyMileage);
        }

        List<WorkOrderPart> fitted = workOrderPartRepository.findByWorkOrderId(job.getId());
        for (WorkOrderPart part : fitted) {
            if (part.getWarrantyMonths() != null && part.getWarrantyMonths() > 0) {
                part.setWarrantyUntil(today.plusMonths(part.getWarrantyMonths()));
            }
        }
        workOrderPartRepository.saveAll(fitted);
    }

    /** Add a spare part to a work order and issue it from stock in one transaction. */
    @Transactional
    public JobResponse addPart(Long jobId, WorkOrderPartRequest request) {
        MaintenanceJob job = requireWorkPermission(jobId);

        SparePart part = sparePartRepository.findById(request.sparePartId())
                .orElseThrow(() -> new ResourceNotFoundException("Spare part not found: " + request.sparePartId()));

        // Draw the quantity from stock (throws if insufficient) and audit it.
        sparePartService.recordMovement(part.getId(),
                new StockMovementRequest(InventoryTransaction.Type.ISSUE, request.quantity(),
                        "Work order #" + jobId, jobId));

        WorkOrderPart line = new WorkOrderPart();
        line.setWorkOrderId(jobId);
        line.setSparePartId(part.getId());
        line.setPartName(part.getName());
        line.setQuantity(request.quantity());
        line.setUnitPrice(part.getUnitPrice());
        line.setWarrantyMonths(part.getWarrantyMonths());
        // A part fitted to an already-completed job inherits the warranty from today.
        if (job.getCompletedAt() != null && part.getWarrantyMonths() != null && part.getWarrantyMonths() > 0) {
            line.setWarrantyUntil(LocalDate.now().plusMonths(part.getWarrantyMonths()));
        }
        workOrderPartRepository.save(line);

        job.setUpdatedAt(Instant.now());
        jobRepository.save(job);
        return JobResponse.from(job, workOrderPartRepository.findByWorkOrderId(jobId), clockedHours(jobId));
    }

    private MaintenanceJob requireWorkPermission(Long jobId) {
        MaintenanceJob job = jobRepository.findById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("Job not found: " + jobId));
        if (!SecurityUtils.isStaffOverseer()) {
            if (job.getMechanic() == null
                    || !job.getMechanic().getId().equals(SecurityUtils.currentUserId())) {
                throw new AccessDeniedException("You are not assigned to this job");
            }
        }
        return job;
    }

    /** Read-visibility rules matching {@link #listVisibleJobs()}. */
    private MaintenanceJob findVisible(Long id) {
        MaintenanceJob job = jobRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Job not found: " + id));

        if (SecurityUtils.isStaffOverseer()) {
            return job;
        }
        if (SecurityUtils.hasRole(Role.MECHANIC)) {
            if (job.getMechanic() != null
                    && job.getMechanic().getId().equals(SecurityUtils.currentUserId())) {
                return job;
            }
            throw new AccessDeniedException("You are not assigned to this job");
        }
        // CUSTOMER: only their own vehicle's jobs (equipment jobs are staff-only).
        if (job.getVehicle() != null
                && job.getVehicle().getOwner().getId().equals(SecurityUtils.currentUserId())) {
            return job;
        }
        throw new AccessDeniedException("This job is not associated with your account");
    }
}
