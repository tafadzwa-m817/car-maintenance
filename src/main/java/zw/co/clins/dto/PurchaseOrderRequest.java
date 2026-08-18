package zw.co.clins.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record PurchaseOrderRequest(
        @NotNull Long supplierId,
        LocalDate expectedDate,
        String notes,
        @NotEmpty @Valid List<Line> lines) {

    public record Line(
            @NotNull Long sparePartId,
            @NotNull @Positive Integer quantity,
            @PositiveOrZero BigDecimal unitCost) {
    }
}
