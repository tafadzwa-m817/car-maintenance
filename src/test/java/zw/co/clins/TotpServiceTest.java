package zw.co.clins;

import zw.co.clins.security.TotpService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * TOTP is implemented here rather than pulled in as a dependency, so the
 * algorithm itself is worth pinning: codes must match what an authenticator app
 * produces, and the drift window must be exactly as wide as intended.
 */
class TotpServiceTest {

    private final TotpService totp = new TotpService("Test Issuer", 1);

    private String codeForNow(String secret, long stepOffset) {
        long step = Instant.now().getEpochSecond() / 30 + stepOffset;
        return totp.generate(totp.decodeSecret(secret), step);
    }

    @Test
    @DisplayName("a generated secret round-trips through Base32 and yields six-digit codes")
    void generatesUsableSecrets() {
        String secret = totp.generateSecret();

        assertThat(secret).matches("[A-Z2-7]+");
        assertThat(totp.decodeSecret(secret)).hasSize(20);
        assertThat(codeForNow(secret, 0)).matches("\\d{6}");
    }

    @Test
    @DisplayName("the current code verifies")
    void currentCodeVerifies() {
        String secret = totp.generateSecret();
        assertThat(totp.verify(secret, codeForNow(secret, 0))).isTrue();
    }

    @Test
    @DisplayName("one step either side is accepted, to absorb clock drift")
    void adjacentStepsAreAccepted() {
        String secret = totp.generateSecret();

        assertThat(totp.verify(secret, codeForNow(secret, -1))).isTrue();
        assertThat(totp.verify(secret, codeForNow(secret, 1))).isTrue();
    }

    @Test
    @DisplayName("a code from further out is rejected")
    void distantStepsAreRejected() {
        String secret = totp.generateSecret();

        assertThat(totp.verify(secret, codeForNow(secret, -5))).isFalse();
        assertThat(totp.verify(secret, codeForNow(secret, 5))).isFalse();
    }

    @Test
    @DisplayName("malformed input is rejected rather than throwing")
    void malformedInputIsRejected() {
        String secret = totp.generateSecret();

        assertThat(totp.verify(secret, "12345")).isFalse();
        assertThat(totp.verify(secret, "abcdef")).isFalse();
        assertThat(totp.verify(secret, "")).isFalse();
        assertThat(totp.verify(secret, null)).isFalse();
        assertThat(totp.verify(null, "123456")).isFalse();
    }

    @Test
    @DisplayName("a code from a different secret does not verify")
    void codesAreSecretSpecific() {
        String mine = totp.generateSecret();
        String theirs = totp.generateSecret();

        assertThat(totp.verify(mine, codeForNow(theirs, 0))).isFalse();
    }

    @Test
    @DisplayName("the provisioning URI carries everything an app needs to enrol")
    void provisioningUriIsWellFormed() {
        String secret = totp.generateSecret();
        String uri = totp.provisioningUri(secret, "mechanic");

        assertThat(uri).startsWith("otpauth://totp/");
        assertThat(uri).contains("secret=" + secret);
        assertThat(uri).contains("digits=6");
        assertThat(uri).contains("period=30");
        assertThat(uri).contains("Test+Issuer");
    }

    /**
     * The published RFC 6238 vector for the ASCII secret "12345678901234567890",
     * which is what an authenticator would compute for that key at T=59.
     */
    @Test
    @DisplayName("matches the RFC 6238 reference vector")
    void matchesReferenceVector() {
        byte[] key = "12345678901234567890".getBytes();
        assertThat(totp.generate(key, 59L / 30)).isEqualTo("287082");
    }
}
