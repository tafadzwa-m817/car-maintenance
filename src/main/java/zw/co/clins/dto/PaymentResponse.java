package zw.co.clins.dto;

import zw.co.clins.entity.Payment;
import zw.co.clins.entity.PaymentMethod;

import java.math.BigDecimal;
import java.time.Instant;

public record PaymentResponse(
        Long id,
        Long invoiceId,
        BigDecimal amount,
        PaymentMethod method,
        String reference,
        String note,
        Instant receivedAt,
        Long receivedByUserId,
        String receivedByUsername) {

    public static PaymentResponse from(Payment p) {
        return new PaymentResponse(p.getId(), p.getInvoiceId(), p.getAmount(), p.getMethod(),
                p.getReference(), p.getNote(), p.getReceivedAt(),
                p.getReceivedByUserId(), p.getReceivedByUsername());
    }
}
