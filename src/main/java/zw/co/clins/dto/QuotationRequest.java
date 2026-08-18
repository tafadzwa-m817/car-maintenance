package zw.co.clins.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record QuotationRequest(
        @NotNull Long customerUserId,
        Long vehicleId,
        String title,
        BigDecimal taxRate,
        LocalDate validUntil,
        String currency,
        @Valid List<LineItemDto> lines) {
}
