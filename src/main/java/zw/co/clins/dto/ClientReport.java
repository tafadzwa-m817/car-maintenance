package zw.co.clins.dto;

import java.math.BigDecimal;
import java.util.List;

/** A customer-facing summary of a client's fleet and account activity. */
public record ClientReport(
        Long customerUserId,
        String customerName,
        long vehicleCount,
        long workOrdersTotal,
        long workOrdersOpen,
        long workOrdersCompleted,
        BigDecimal outstandingInvoiceTotal,
        List<JobResponse> recentWorkOrders) {
}
