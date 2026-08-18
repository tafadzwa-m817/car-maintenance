package zw.co.clins.dto;

import zw.co.clins.entity.Role;

import java.util.Set;

/**
 * The result of authenticating. When {@code mfaRequired} is true the password was
 * correct but no session is issued yet: {@code token} and {@code refreshToken} are
 * null, and the caller must present a TOTP code alongside {@code mfaToken}.
 */
public record AuthResponse(
        String token,
        String refreshToken,
        long expiresInSeconds,
        String username,
        String fullName,
        Set<Role> roles,
        boolean mustChangePassword,
        boolean mfaRequired,
        String mfaToken) {

    /** A completed sign-in. */
    public static AuthResponse session(String token, String refreshToken, long expiresInSeconds,
                                       String username, String fullName, Set<Role> roles,
                                       boolean mustChangePassword) {
        return new AuthResponse(token, refreshToken, expiresInSeconds, username, fullName,
                roles, mustChangePassword, false, null);
    }

    /** Password accepted, second factor still outstanding. */
    public static AuthResponse mfaChallenge(String username, String mfaToken) {
        return new AuthResponse(null, null, 0, username, null, Set.of(), false, true, mfaToken);
    }
}
