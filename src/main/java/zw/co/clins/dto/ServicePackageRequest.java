package zw.co.clins.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;

import java.math.BigDecimal;
import java.util.List;

public record ServicePackageRequest(
        @NotBlank String code,
        @NotBlank String name,
        String description,
        @PositiveOrZero BigDecimal labourHours,
        @PositiveOrZero BigDecimal fixedPrice,
        String appliesTo,
        Boolean active,
        @Valid List<Item> items) {

    public record Item(
            @NotNull Long sparePartId,
            @NotNull @Positive Integer quantity) {
    }
}
