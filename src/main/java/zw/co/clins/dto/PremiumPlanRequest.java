package zw.co.clins.dto;

import jakarta.validation.constraints.NotBlank;

import java.math.BigDecimal;

public record PremiumPlanRequest(
        @NotBlank String name,
        String tier,
        BigDecimal monthlyPrice,
        String benefits,
        Boolean active) {
}
