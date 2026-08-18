package zw.co.clins.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * A vehicle's complete service logbook: every work order, the parts fitted, what
 * was billed and what was paid, on one timeline.
 */
public record VehicleHistory(
        Long vehicleId,
        String vehicleLabel,
        String ownerName,
        Integer currentMileage,
        int totalWorkOrders,
        int completedWorkOrders,
        int openWorkOrders,
        BigDecimal totalBilled,
        BigDecimal totalPaid,
        BigDecimal totalOutstanding,
        LocalDate lastServiceDate,
        List<Entry> entries) {

    public record Entry(
            Instant at,
            String kind,
            Long referenceId,
            String title,
            String detail,
            String status,
            BigDecimal amount) {
    }
}
