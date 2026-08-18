package zw.co.clins.dto;

import jakarta.validation.constraints.NotBlank;

/** A six-digit code from the user's authenticator app. */
public record TotpVerifyRequest(@NotBlank String code) {
}
