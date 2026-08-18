package zw.co.clins.dto;

import zw.co.clins.entity.FiscalReceipt;

import java.math.BigDecimal;
import java.time.Instant;

public record FiscalReceiptResponse(
        Long id,
        Long invoiceId,
        FiscalReceipt.Status status,
        String deviceId,
        Integer fiscalDayNumber,
        Long receiptNumber,
        Long receiptGlobalNumber,
        String verificationCode,
        String verificationUrl,
        String currency,
        BigDecimal total,
        BigDecimal taxAmount,
        String errorMessage,
        int attempts,
        Instant createdAt,
        Instant submittedAt) {

    public static FiscalReceiptResponse from(FiscalReceipt r) {
        return new FiscalReceiptResponse(r.getId(), r.getInvoiceId(), r.getStatus(), r.getDeviceId(),
                r.getFiscalDayNumber(), r.getReceiptNumber(), r.getReceiptGlobalNumber(),
                r.getVerificationCode(), r.getVerificationUrl(), r.getCurrency(), r.getTotal(),
                r.getTaxAmount(), r.getErrorMessage(), r.getAttempts(),
                r.getCreatedAt(), r.getSubmittedAt());
    }
}
