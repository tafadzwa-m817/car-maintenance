package zw.co.clins.dto;

import jakarta.validation.constraints.NotNull;

import java.time.Instant;

/** A position report posted by a tracking device. */
public record GpsPingRequest(
        @NotNull Long vehicleId,
        @NotNull Double latitude,
        @NotNull Double longitude,
        Double speedKph,
        Double heading,
        String deviceId,
        Instant recordedAt) {
}
