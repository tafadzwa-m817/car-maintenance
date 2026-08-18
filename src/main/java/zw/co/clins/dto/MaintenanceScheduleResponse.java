package zw.co.clins.dto;

import zw.co.clins.entity.MaintenanceSchedule;
import zw.co.clins.entity.ScheduleTrigger;

import java.time.LocalDate;

public record MaintenanceScheduleResponse(
        Long id,
        String name,
        Long vehicleId,
        Long equipmentId,
        ScheduleTrigger trigger,
        double intervalValue,
        String taskDescription,
        boolean active,
        LocalDate lastServiceDate,
        Integer lastServiceMileage,
        Double lastServiceRunHours) {

    public static MaintenanceScheduleResponse from(MaintenanceSchedule s) {
        return new MaintenanceScheduleResponse(
                s.getId(), s.getName(),
                s.getVehicle() != null ? s.getVehicle().getId() : null,
                s.getEquipment() != null ? s.getEquipment().getId() : null,
                s.getTrigger(), s.getIntervalValue(), s.getTaskDescription(), s.isActive(),
                s.getLastServiceDate(), s.getLastServiceMileage(), s.getLastServiceRunHours());
    }
}
