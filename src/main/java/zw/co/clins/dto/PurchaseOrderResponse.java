package zw.co.clins.dto;

import zw.co.clins.entity.PurchaseOrder;
import zw.co.clins.entity.PurchaseOrderStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record PurchaseOrderResponse(
        Long id,
        String reference,
        Long supplierId,
        String supplierName,
        PurchaseOrderStatus status,
        List<Line> lines,
        BigDecimal total,
        LocalDate expectedDate,
        String notes,
        Long createdByUserId,
        Instant createdAt,
        Instant sentAt,
        Instant receivedAt) {

    public record Line(
            Long id,
            Long sparePartId,
            String partNumber,
            String partName,
            int quantityOrdered,
            int quantityReceived,
            int quantityOutstanding,
            BigDecimal unitCost,
            BigDecimal lineTotal) {
    }

    public static PurchaseOrderResponse from(PurchaseOrder po) {
        List<Line> lines = po.getLines().stream()
                .map(l -> new Line(
                        l.getId(),
                        l.getSparePart().getId(),
                        l.getSparePart().getPartNumber(),
                        l.getSparePart().getName(),
                        l.getQuantityOrdered(),
                        l.getQuantityReceived(),
                        l.getQuantityOutstanding(),
                        l.getUnitCost(),
                        l.getLineTotal()))
                .toList();

        return new PurchaseOrderResponse(
                po.getId(), po.getReference(), po.getSupplier().getId(), po.getSupplier().getName(),
                po.getStatus(), lines, po.getTotal(), po.getExpectedDate(), po.getNotes(),
                po.getCreatedByUserId(), po.getCreatedAt(), po.getSentAt(), po.getReceivedAt());
    }
}
