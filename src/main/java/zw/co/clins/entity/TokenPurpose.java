package zw.co.clins.entity;

/**
 * Why a password-setting token was issued. Both kinds work the same way — a
 * single-use link that lets someone choose a password — but the wording shown to
 * the recipient and the lifetime differ.
 */
public enum TokenPurpose {
    /** A new account is waiting for its owner to choose a first password. */
    INVITATION,
    /** An existing account holder forgot their password, or an admin reset it. */
    RESET
}
