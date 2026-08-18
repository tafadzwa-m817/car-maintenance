package zw.co.clins.dto;

import zw.co.clins.entity.ScheduleTrigger;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record MaintenanceScheduleRequest(
        @NotBlank String name,
        Long vehicleId,
        Long equipmentId,
        @NotNull ScheduleTrigger trigger,
        @Positive double intervalValue,
        String taskDescription,
        Boolean active) {
}
