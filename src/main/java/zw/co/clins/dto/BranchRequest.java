package zw.co.clins.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record BranchRequest(
        @NotBlank String name,
        String code,
        String address,
        String phone,
        @Email String email,
        Long managerUserId,
        Boolean active) {
}
