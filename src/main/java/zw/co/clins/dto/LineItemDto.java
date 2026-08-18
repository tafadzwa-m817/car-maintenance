package zw.co.clins.dto;

import zw.co.clins.entity.LineItem;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record LineItemDto(
        @NotBlank String description,
        @NotNull BigDecimal quantity,
        @NotNull BigDecimal unitPrice,
        BigDecimal lineTotal) {

    public static LineItemDto from(LineItem li) {
        return new LineItemDto(li.getDescription(), li.getQuantity(), li.getUnitPrice(), li.getLineTotal());
    }

    public LineItem toEntity() {
        return new LineItem(description, quantity, unitPrice);
    }
}
