package zw.co.clins.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;

import java.math.BigDecimal;
import java.util.List;

public record InspectionTemplateRequest(
        @NotBlank String name,
        String description,
        Boolean active,
        @NotEmpty @Valid List<Item> items) {

    public record Item(
            @NotBlank String section,
            @NotBlank String label,
            Long suggestedSparePartId,
            BigDecimal suggestedLabourHours) {
    }
}
