package zw.co.clins.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PositiveOrZero;

import java.math.BigDecimal;

public record SparePartRequest(
        @NotBlank String partNumber,
        @NotBlank String name,
        String category,
        String description,
        @PositiveOrZero BigDecimal unitPrice,
        @PositiveOrZero Integer reorderLevel,
        String location,
        Long preferredSupplierId,
        @PositiveOrZero Integer warrantyMonths) {
}
