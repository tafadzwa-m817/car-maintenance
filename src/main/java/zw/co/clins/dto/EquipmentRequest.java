package zw.co.clins.dto;

import zw.co.clins.entity.EquipmentStatus;
import jakarta.validation.constraints.NotBlank;

import java.time.LocalDate;

public record EquipmentRequest(
        @NotBlank String name,
        String category,
        String serialNumber,
        String manufacturer,
        String model,
        EquipmentStatus status,
        String location,
        LocalDate purchaseDate,
        Double runHours,
        String notes,
        Long branchId) {
}
