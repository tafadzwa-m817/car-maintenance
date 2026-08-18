package zw.co.clins.dto;

import java.time.LocalDate;
import java.util.List;

/** Everything still under warranty for one vehicle. */
public record WarrantyCoverage(
        Long vehicleId,
        String vehicleLabel,
        Integer currentMileage,
        List<Item> items) {

    /**
     * One covered thing: either the labour on a completed work order, or a single
     * part fitted during it.
     */
    public record Item(
            String kind,
            Long workOrderId,
            String description,
            LocalDate warrantyUntil,
            Integer warrantyUntilMileage,
            long daysRemaining,
            boolean mileageExceeded,
            boolean active) {
    }
}
