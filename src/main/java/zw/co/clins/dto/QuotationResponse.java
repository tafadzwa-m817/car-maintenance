package zw.co.clins.dto;

import zw.co.clins.entity.Quotation;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record QuotationResponse(
        Long id,
        Long customerUserId,
        Long vehicleId,
        String title,
        List<LineItemDto> lines,
        BigDecimal taxRate,
        BigDecimal subtotal,
        BigDecimal taxAmount,
        BigDecimal total,
        Quotation.Status status,
        LocalDate validUntil,
        Long workOrderId,
        String rejectionReason,
        Instant decidedAt,
        Instant createdAt,
        String currency,
        BigDecimal exchangeRateToBase,
        BigDecimal baseTotal) {

    public static QuotationResponse from(Quotation q) {
        return new QuotationResponse(
                q.getId(), q.getCustomerUserId(), q.getVehicleId(), q.getTitle(),
                q.getLines().stream().map(LineItemDto::from).toList(),
                q.getTaxRate(), q.getSubtotal(), q.getTaxAmount(), q.getTotal(),
                q.getStatus(), q.getValidUntil(), q.getWorkOrderId(), q.getRejectionReason(),
                q.getDecidedAt(), q.getCreatedAt(),
                q.getCurrency(), q.getExchangeRateToBase(), q.getBaseTotal());
    }
}
