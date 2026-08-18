package zw.co.clins.dto;

import zw.co.clins.entity.PaymentMethod;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Records money received against an invoice. Omit {@code amount} to settle the
 * full outstanding balance.
 */
public record PaymentRequest(
        @Positive BigDecimal amount,
        @NotNull PaymentMethod method,
        String reference,
        String note,
        Instant receivedAt) {
}
