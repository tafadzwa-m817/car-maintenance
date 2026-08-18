package zw.co.clins.dto;

import zw.co.clins.entity.Equipment;
import zw.co.clins.entity.EquipmentStatus;

import java.time.LocalDate;

public record EquipmentResponse(
        Long id,
        String name,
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

    public static EquipmentResponse from(Equipment e) {
        return new EquipmentResponse(e.getId(), e.getName(), e.getCategory(), e.getSerialNumber(),
                e.getManufacturer(), e.getModel(), e.getStatus(), e.getLocation(),
                e.getPurchaseDate(), e.getRunHours(), e.getNotes(), e.getBranchId());
    }
}
