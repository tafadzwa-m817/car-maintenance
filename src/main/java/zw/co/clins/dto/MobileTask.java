package zw.co.clins.dto;

import zw.co.clins.entity.JobStatus;
import zw.co.clins.entity.MaintenanceJob;
import zw.co.clins.entity.WorkOrderPriority;

import java.time.LocalDate;

/** A trimmed work-order view for the technician mobile task list. */
public record MobileTask(
        Long id,
        String assetLabel,
        String description,
        JobStatus status,
        WorkOrderPriority priority,
        LocalDate dueDate) {

    public static MobileTask from(MaintenanceJob j) {
        String label;
        if (j.getVehicle() != null) {
            var v = j.getVehicle();
            label = v.getMake() + " " + v.getModel() + " (" + v.getLicensePlate() + ")";
        } else if (j.getEquipment() != null) {
            label = j.getEquipment().getName();
        } else {
            label = "(no asset)";
        }
        return new MobileTask(j.getId(), label, j.getDescription(),
                j.getStatus(), j.getPriority(), j.getDueDate());
    }
}
