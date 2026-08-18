package zw.co.clins.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PositiveOrZero;

public record SupplierRequest(
        @NotBlank String name,
        String contactName,
        @Email String email,
        String phone,
        String address,
        String paymentTerms,
        @PositiveOrZero Integer leadTimeDays,
        String notes,
        Boolean active) {
}
