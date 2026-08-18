package zw.co.clins.dto;

import zw.co.clins.entity.JobStatus;
import zw.co.clins.entity.MaintenanceJob;
import zw.co.clins.entity.WorkOrderPart;
import zw.co.clins.entity.WorkOrderPriority;
import zw.co.clins.entity.WorkOrderType;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record JobResponse(
        Long id,
        String assetType,
        Long vehicleId,
        Long equipmentId,
        String assetLabel,
        String description,
        JobStatus status,
        WorkOrderPriority priority,
        WorkOrderType type,
        LocalDate dueDate,
        Long mechanicId,
        String mechanicName,
        String workNotes,
        Double laborHours,
        BigDecimal cost,
        BigDecimal partsCost,
        List<PartLine> parts,
        Instant createdAt,
        Instant updatedAt,
        Instant completedAt,
        Double turnaroundHours,
        Boolean onTime,
        LocalDate warrantyUntilDate,
        Integer warrantyUntilMileage,
        boolean underLabourWarranty,
        boolean warrantyClaim,
        Long branchId,
        Double clockedHours) {

    public record PartLine(Long sparePartId, String partName, int quantity,
                           BigDecimal unitPrice, BigDecimal lineTotal,
                           Integer warrantyMonths, LocalDate warrantyUntil, boolean underWarranty) {
    }

    public static JobResponse from(MaintenanceJob job) {
        return from(job, List.of(), null);
    }

    public static JobResponse from(MaintenanceJob job, List<WorkOrderPart> partsUsed) {
        return from(job, partsUsed, null);
    }

    /** @param clockedHours measured labour from the time clock, or null if not loaded */
    public static JobResponse from(MaintenanceJob job, List<WorkOrderPart> partsUsed, Double clockedHours) {
        String assetType;
        String label;
        Long vehicleId = null;
        Long equipmentId = null;

        if (job.getVehicle() != null) {
            var v = job.getVehicle();
            assetType = "VEHICLE";
            vehicleId = v.getId();
            label = v.getYear() + " " + v.getMake() + " " + v.getModel() + " (" + v.getLicensePlate() + ")";
        } else if (job.getEquipment() != null) {
            var e = job.getEquipment();
            assetType = "EQUIPMENT";
            equipmentId = e.getId();
            label = e.getName() + (e.getSerialNumber() != null ? " (" + e.getSerialNumber() + ")" : "");
        } else {
            assetType = "UNASSIGNED";
            label = "(no asset)";
        }

        List<PartLine> lines = partsUsed.stream()
                .map(p -> new PartLine(p.getSparePartId(), p.getPartName(), p.getQuantity(),
                        p.getUnitPrice(), p.getLineTotal(), p.getWarrantyMonths(),
                        p.getWarrantyUntil(), p.isUnderWarranty()))
                .toList();
        BigDecimal partsCost = lines.stream()
                .map(PartLine::lineTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        return new JobResponse(
                job.getId(),
                assetType,
                vehicleId,
                equipmentId,
                label,
                job.getDescription(),
                job.getStatus(),
                job.getPriority(),
                job.getType(),
                job.getDueDate(),
                job.getMechanic() != null ? job.getMechanic().getId() : null,
                job.getMechanic() != null ? job.getMechanic().getFullName() : null,
                job.getWorkNotes(),
                job.getLaborHours(),
                job.getCost(),
                partsCost,
                lines,
                job.getCreatedAt(),
                job.getUpdatedAt(),
                job.getCompletedAt(),
                job.getTurnaroundHours(),
                job.getOnTime(),
                job.getWarrantyUntilDate(),
                job.getWarrantyUntilMileage(),
                job.isUnderLabourWarranty(),
                job.isWarrantyClaim(),
                job.getBranchId(),
                clockedHours);
    }
}
