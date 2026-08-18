package zw.co.clins.dto;

import jakarta.validation.constraints.NotBlank;

/** Completes a sign-in that was held for a second factor. */
public record MfaLoginRequest(
        @NotBlank String mfaToken,
        @NotBlank String code) {
}
