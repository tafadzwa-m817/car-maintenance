package zw.co.clins.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

public record PerformanceReport(
        Instant generatedAt,
        long totalWorkOrders,
        Map<String, Long> workOrdersByStatus,
        Map<String, Long> workOrdersByPriority,
        BigDecimal revenuePaid,
        BigDecimal revenueOutstanding,
        Sla sla,
        List<TechnicianStat> technicians) {

    /**
     * Promised-versus-actual delivery. Only jobs that were both completed and given
     * a due date can be judged, so {@code measured} is reported alongside the rate.
     */
    public record Sla(
            long completed,
            long measured,
            long onTime,
            long late,
            Double onTimeRate,
            Double averageTurnaroundHours,
            long warrantyClaims) {
    }

    public record TechnicianStat(
            Long technicianUserId,
            String name,
            long assigned,
            long completed,
            long inProgress,
            long onTime,
            long late,
            Double onTimeRate,
            Double averageTurnaroundHours) {
    }
}
