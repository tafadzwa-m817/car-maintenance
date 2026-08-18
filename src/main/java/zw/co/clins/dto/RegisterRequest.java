package zw.co.clins.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Public self-registration. The caller sets their own password and the account is
 * always created as a CUSTOMER — there is no role field, so this endpoint cannot
 * be used to mint a privileged account. Staff accounts are created by an admin
 * through {@link CreateUserRequest}, which sends an invitation instead.
 */
public record RegisterRequest(
        @NotBlank @Size(min = 3, max = 50) String username,
        @NotBlank @Email String email,
        @NotBlank @Size(min = 8, max = 100) String password,
        @NotBlank String fullName) {
}
