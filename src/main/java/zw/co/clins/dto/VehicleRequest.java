package zw.co.clins.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record VehicleRequest(
        @NotBlank String make,
        @NotBlank String model,
        @NotNull @Min(1900) Integer year,
        @NotBlank String licensePlate,
        String vin,
        Integer mileage) {
}
