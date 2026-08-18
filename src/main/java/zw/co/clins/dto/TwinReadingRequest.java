package zw.co.clins.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.Instant;

public record TwinReadingRequest(
        @NotBlank String assetType,
        @NotNull Long assetId,
        @NotBlank String metric,
        @NotNull Double value,
        String unit,
        Instant recordedAt) {
}
