package zw.co.clins.dto;

import zw.co.clins.entity.Role;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * An administrator creating an account for someone else. Deliberately has no
 * password field: the account is created without a usable one and the new user
 * is emailed an invitation link to choose their own. Nobody — not even an
 * admin — ever knows another person's password.
 */
public record CreateUserRequest(
        @NotBlank @Size(min = 3, max = 50) String username,
        @NotBlank @Email String email,
        @NotBlank String fullName,
        @NotNull Role role,
        Long branchId) {
}
