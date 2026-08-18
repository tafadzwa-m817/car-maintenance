package zw.co.clins.dto;

import zw.co.clins.entity.Invoice;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record InvoiceResponse(
        Long id,
        Long customerUserId,
        Long workOrderId,
        Long quotationId,
        List<LineItemDto> lines,
        BigDecimal taxRate,
        BigDecimal subtotal,
        BigDecimal taxAmount,
        BigDecimal total,
        Invoice.Status status,
        Instant issuedAt,
        LocalDate dueDate,
        Instant paidAt,
        BigDecimal amountPaid,
        BigDecimal balance,
        String currency,
        BigDecimal exchangeRateToBase,
        BigDecimal baseTotal) {

    public static InvoiceResponse from(Invoice inv) {
        return new InvoiceResponse(
                inv.getId(), inv.getCustomerUserId(), inv.getWorkOrderId(), inv.getQuotationId(),
                inv.getLines().stream().map(LineItemDto::from).toList(),
                inv.getTaxRate(), inv.getSubtotal(), inv.getTaxAmount(), inv.getTotal(),
                inv.getStatus(), inv.getIssuedAt(), inv.getDueDate(), inv.getPaidAt(),
                inv.getAmountPaid(), inv.getBalance(),
                inv.getCurrency(), inv.getExchangeRateToBase(), inv.getBaseTotal());
    }
}
