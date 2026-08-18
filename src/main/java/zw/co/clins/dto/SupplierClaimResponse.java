package zw.co.clins.dto;

import zw.co.clins.entity.SupplierClaim;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public record SupplierClaimResponse(
        Long id,
        String reference,
        Long supplierId,
        String supplierName,
        Long sparePartId,
        String partNumber,
        String partName,
        Long originalWorkOrderId,
        Long reworkWorkOrderId,
        Long purchaseOrderId,
        int quantity,
        BigDecimal claimedAmount,
        BigDecimal creditedAmount,
        SupplierClaim.Status status,
        String faultDescription,
        String supplierReference,
        String notes,
        LocalDate partFittedOn,
        Instant createdAt,
        Instant submittedAt,
        Instant settledAt) {

    public static SupplierClaimResponse from(SupplierClaim c) {
        return new SupplierClaimResponse(
                c.getId(), c.getReference(), c.getSupplier().getId(), c.getSupplier().getName(),
                c.getSparePart().getId(), c.getSparePart().getPartNumber(), c.getSparePart().getName(),
                c.getOriginalWorkOrderId(), c.getReworkWorkOrderId(), c.getPurchaseOrderId(),
                c.getQuantity(), c.getClaimedAmount(), c.getCreditedAmount(), c.getStatus(),
                c.getFaultDescription(), c.getSupplierReference(), c.getNotes(), c.getPartFittedOn(),
                c.getCreatedAt(), c.getSubmittedAt(), c.getSettledAt());
    }
}
