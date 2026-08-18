package zw.co.clins.dto;

import zw.co.clins.entity.ExchangeRate;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public record ExchangeRateResponse(
        Long id,
        String currency,
        BigDecimal rate,
        LocalDate effectiveFrom,
        String source,
        Instant createdAt) {

    public static ExchangeRateResponse from(ExchangeRate r) {
        return new ExchangeRateResponse(r.getId(), r.getCurrency(), r.getRate(),
                r.getEffectiveFrom(), r.getSource(), r.getCreatedAt());
    }
}
