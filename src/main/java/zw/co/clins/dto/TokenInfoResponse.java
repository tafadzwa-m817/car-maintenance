package zw.co.clins.dto;

import zw.co.clins.entity.TokenPurpose;

/**
 * Lets the set-password screen check a link before the user types anything, and
 * word itself correctly for an invitation versus a reset. Carries the display
 * name only — never anything that would let a guessed token reveal an account.
 */
public record TokenInfoResponse(
        boolean valid,
        TokenPurpose purpose,
        String fullName) {

    public static TokenInfoResponse invalid() {
        return new TokenInfoResponse(false, null, null);
    }
}
