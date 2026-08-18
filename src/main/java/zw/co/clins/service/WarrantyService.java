package zw.co.clins.service;

import zw.co.clins.dto.WarrantyCoverage;
import zw.co.clins.entity.MaintenanceJob;
import zw.co.clins.entity.Role;
import zw.co.clins.entity.Vehicle;
import zw.co.clins.entity.WorkOrderPart;
import zw.co.clins.exception.BadRequestException;
import zw.co.clins.exception.ResourceNotFoundException;
import zw.co.clins.repository.MaintenanceJobRepository;
import zw.co.clins.repository.VehicleRepository;
import zw.co.clins.repository.WorkOrderPartRepository;
import zw.co.clins.security.SecurityUtils;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

/**
 * Warranty coverage derived from completed work: labour is covered for a fixed
 * period (and mileage) after completion, and each fitted part for its own period.
 * Nothing is stored separately — coverage is read off the work orders themselves,
 * so it can never drift from the job history.
 */
@Service
public class WarrantyService {

    private final MaintenanceJobRepository jobRepository;
    private final WorkOrderPartRepository partRepository;
    private final VehicleRepository vehicleRepository;
    private final AuditService auditService;

    public WarrantyService(MaintenanceJobRepository jobRepository,
                           WorkOrderPartRepository partRepository,
                           VehicleRepository vehicleRepository,
                           AuditService auditService) {
        this.jobRepository = jobRepository;
        this.partRepository = partRepository;
        this.vehicleRepository = vehicleRepository;
        this.auditService = auditService;
    }

    /** Coverage for one vehicle, including items that have already lapsed. */
    @Transactional(readOnly = true)
    public WarrantyCoverage forVehicle(Long vehicleId, boolean activeOnly) {
        Vehicle vehicle = vehicleRepository.findById(vehicleId)
                .orElseThrow(() -> new ResourceNotFoundException("Vehicle not found: " + vehicleId));
        requireVisible(vehicle);

        LocalDate today = LocalDate.now();
        List<WarrantyCoverage.Item> items = new ArrayList<>();

        for (MaintenanceJob job : jobRepository.findByVehicleIdOrderByCreatedAtDesc(vehicleId)) {
            if (job.getCompletedAt() == null) {
                continue;
            }

            if (job.getWarrantyUntilDate() != null) {
                items.add(labourItem(job, vehicle, today));
            }

            for (WorkOrderPart part : partRepository.findByWorkOrderId(job.getId())) {
                if (part.getWarrantyUntil() == null) {
                    continue;
                }
                items.add(new WarrantyCoverage.Item(
                        "PART",
                        job.getId(),
                        part.getPartName() + " x" + part.getQuantity(),
                        part.getWarrantyUntil(),
                        null,
                        ChronoUnit.DAYS.between(today, part.getWarrantyUntil()),
                        false,
                        part.isUnderWarranty()));
            }
        }

        List<WarrantyCoverage.Item> filtered = activeOnly
                ? items.stream().filter(WarrantyCoverage.Item::active).toList()
                : items;

        String label = vehicle.getYear() + " " + vehicle.getMake() + " " + vehicle.getModel()
                + " (" + vehicle.getLicensePlate() + ")";
        return new WarrantyCoverage(vehicle.getId(), label, vehicle.getMileage(), filtered);
    }

    /** Every vehicle with live warranty cover. Staff view. */
    @Transactional(readOnly = true)
    public List<WarrantyCoverage> activeCoverage() {
        return jobRepository
                .findByWarrantyUntilDateGreaterThanEqualOrderByWarrantyUntilDateAsc(LocalDate.now())
                .stream()
                .filter(j -> j.getVehicle() != null)
                .map(j -> j.getVehicle().getId())
                .distinct()
                .map(vehicleId -> forVehicle(vehicleId, true))
                .toList();
    }

    /**
     * Flags a work order as rework covered by an earlier job's warranty. The
     * original job must still be in warranty, which is what makes the claim valid.
     */
    @Transactional
    public void flagAsClaim(Long workOrderId, Long originalWorkOrderId) {
        MaintenanceJob claim = jobRepository.findById(workOrderId)
                .orElseThrow(() -> new ResourceNotFoundException("Work order not found: " + workOrderId));
        MaintenanceJob original = jobRepository.findById(originalWorkOrderId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Original work order not found: " + originalWorkOrderId));

        if (!original.isUnderLabourWarranty()) {
            throw new BadRequestException("Work order #" + originalWorkOrderId
                    + " is not under warranty"
                    + (original.getWarrantyUntilDate() != null
                    ? " (expired " + original.getWarrantyUntilDate() + ")" : ""));
        }

        claim.setWarrantyClaim(true);
        jobRepository.save(claim);

        auditService.record("WARRANTY_CLAIM_FLAGGED", "WorkOrder", workOrderId,
                "rework under the warranty of work order #" + originalWorkOrderId);
    }

    private WarrantyCoverage.Item labourItem(MaintenanceJob job, Vehicle vehicle, LocalDate today) {
        boolean mileageExceeded = job.getWarrantyUntilMileage() != null
                && vehicle.getMileage() != null
                && vehicle.getMileage() > job.getWarrantyUntilMileage();

        return new WarrantyCoverage.Item(
                "LABOUR",
                job.getId(),
                job.getDescription(),
                job.getWarrantyUntilDate(),
                job.getWarrantyUntilMileage(),
                ChronoUnit.DAYS.between(today, job.getWarrantyUntilDate()),
                mileageExceeded,
                job.isUnderLabourWarranty() && !mileageExceeded);
    }

    /** Staff see any vehicle; a mechanic or customer only what they are tied to. */
    private void requireVisible(Vehicle vehicle) {
        if (SecurityUtils.isStaffOverseer()) {
            return;
        }
        Long me = SecurityUtils.currentUserId();
        if (vehicle.getOwner() != null && vehicle.getOwner().getId().equals(me)) {
            return;
        }
        if (SecurityUtils.hasRole(Role.MECHANIC)
                && jobRepository.findByVehicleIdOrderByCreatedAtDesc(vehicle.getId()).stream()
                .anyMatch(j -> j.getMechanic() != null && j.getMechanic().getId().equals(me))) {
            return;
        }
        throw new AccessDeniedException("This vehicle is not associated with your account");
    }
}
