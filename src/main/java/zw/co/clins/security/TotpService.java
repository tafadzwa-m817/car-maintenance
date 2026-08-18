package zw.co.clins.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Instant;

/**
 * Time-based one-time passwords, per RFC 6238: HMAC-SHA1 over a 30-second
 * counter, truncated to six digits. Implemented directly rather than pulled in as
 * a dependency — the algorithm is small, stable, and this way the only thing that
 * touches the shared secret is code in this repository.
 *
 * <p>Verification accepts the adjacent steps as well as the current one, which
 * absorbs ordinary clock drift between a phone and the server.
 */
@Service
public class TotpService {

    private static final String ALGORITHM = "HmacSHA1";
    private static final int DIGITS = 6;
    private static final int PERIOD_SECONDS = 30;
    private static final String BASE32 = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";

    private final SecureRandom random = new SecureRandom();
    private final String issuer;
    private final int allowedDrift;

    public TotpService(@Value("${app.security.totp.issuer:Car Maintenance System}") String issuer,
                       @Value("${app.security.totp.allowed-drift-steps:1}") int allowedDrift) {
        this.issuer = issuer;
        this.allowedDrift = Math.max(allowedDrift, 0);
    }

    /** A fresh 160-bit secret, Base32 encoded as authenticator apps expect. */
    public String generateSecret() {
        byte[] bytes = new byte[20];
        random.nextBytes(bytes);
        return base32Encode(bytes);
    }

    /** The otpauth:// URI an authenticator app scans to enrol. */
    public String provisioningUri(String secret, String accountName) {
        return "otpauth://totp/"
                + URLEncoder.encode(issuer, StandardCharsets.UTF_8) + ":"
                + URLEncoder.encode(accountName, StandardCharsets.UTF_8)
                + "?secret=" + secret
                + "&issuer=" + URLEncoder.encode(issuer, StandardCharsets.UTF_8)
                + "&algorithm=SHA1&digits=" + DIGITS + "&period=" + PERIOD_SECONDS;
    }

    /** True when the code matches the current step, or one either side of it. */
    public boolean verify(String secret, String code) {
        if (secret == null || code == null) {
            return false;
        }

        String candidate = code.replaceAll("\\s", "");
        if (!candidate.matches("\\d{" + DIGITS + "}")) {
            return false;
        }

        long step = Instant.now().getEpochSecond() / PERIOD_SECONDS;
        byte[] key = base32Decode(secret);

        for (long offset = -allowedDrift; offset <= allowedDrift; offset++) {
            // Constant-time compare: a code is a secret for its 30 seconds.
            if (constantTimeEquals(generate(key, step + offset), candidate)) {
                return true;
            }
        }
        return false;
    }

    /** The code for a given step. Exposed for tests; production only verifies. */
    public String generate(byte[] key, long step) {
        byte[] counter = new byte[8];
        long value = step;
        for (int i = 7; i >= 0; i--) {
            counter[i] = (byte) (value & 0xFF);
            value >>>= 8;
        }

        try {
            Mac mac = Mac.getInstance(ALGORITHM);
            mac.init(new SecretKeySpec(key, ALGORITHM));
            byte[] hash = mac.doFinal(counter);

            int offset = hash[hash.length - 1] & 0x0F;
            int binary = ((hash[offset] & 0x7F) << 24)
                    | ((hash[offset + 1] & 0xFF) << 16)
                    | ((hash[offset + 2] & 0xFF) << 8)
                    | (hash[offset + 3] & 0xFF);

            int otp = binary % (int) Math.pow(10, DIGITS);
            return String.format("%0" + DIGITS + "d", otp);
        } catch (Exception e) {
            throw new IllegalStateException("Could not generate a TOTP code", e);
        }
    }

    public byte[] decodeSecret(String secret) {
        return base32Decode(secret);
    }

    private boolean constantTimeEquals(String a, String b) {
        if (a.length() != b.length()) {
            return false;
        }
        int difference = 0;
        for (int i = 0; i < a.length(); i++) {
            difference |= a.charAt(i) ^ b.charAt(i);
        }
        return difference == 0;
    }

    // --- Base32 (RFC 4648), which is what authenticator apps use ------------

    private String base32Encode(byte[] data) {
        StringBuilder result = new StringBuilder();
        int buffer = 0;
        int bitsLeft = 0;

        for (byte b : data) {
            buffer = (buffer << 8) | (b & 0xFF);
            bitsLeft += 8;
            while (bitsLeft >= 5) {
                result.append(BASE32.charAt((buffer >> (bitsLeft - 5)) & 0x1F));
                bitsLeft -= 5;
            }
        }
        if (bitsLeft > 0) {
            result.append(BASE32.charAt((buffer << (5 - bitsLeft)) & 0x1F));
        }
        return result.toString();
    }

    private byte[] base32Decode(String encoded) {
        String clean = encoded.replaceAll("[=\\s]", "").toUpperCase();
        byte[] result = new byte[clean.length() * 5 / 8];

        int buffer = 0;
        int bitsLeft = 0;
        int index = 0;

        for (char c : clean.toCharArray()) {
            int value = BASE32.indexOf(c);
            if (value < 0) {
                throw new IllegalArgumentException("Not a Base32 secret");
            }
            buffer = (buffer << 5) | value;
            bitsLeft += 5;
            if (bitsLeft >= 8) {
                result[index++] = (byte) ((buffer >> (bitsLeft - 8)) & 0xFF);
                bitsLeft -= 8;
            }
        }
        return result;
    }
}
