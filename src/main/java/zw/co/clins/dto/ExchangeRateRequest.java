package zw.co.clins.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

public record ExchangeRateRequest(
        @NotBlank @Size(max = 8) String currency,
        @NotNull @Positive BigDecimal rate,
        LocalDate effectiveFrom,
        String source) {
}
