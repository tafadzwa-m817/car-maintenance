package zw.co.clins.dto;

import jakarta.validation.constraints.NotBlank;

/** Accepts either a username or an email address. */
public record ForgotPasswordRequest(@NotBlank String usernameOrEmail) {
}
