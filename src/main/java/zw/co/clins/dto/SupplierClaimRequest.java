package zw.co.clins.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;

import java.math.BigDecimal;
import java.time.LocalDate;

public record SupplierClaimRequest(
        @NotNull Long supplierId,
        @NotNull Long sparePartId,
        Long originalWorkOrderId,
        Long reworkWorkOrderId,
        Long purchaseOrderId,
        @Positive Integer quantity,
        @PositiveOrZero BigDecimal claimedAmount,
        @NotBlank String faultDescription,
        LocalDate partFittedOn,
        String notes) {
}
