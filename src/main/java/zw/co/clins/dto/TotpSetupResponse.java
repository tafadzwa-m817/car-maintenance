package zw.co.clins.dto;

/**
 * Everything an authenticator app needs to enrol. The secret is returned exactly
 * once, at enrolment; it is never readable afterwards.
 */
public record TotpSetupResponse(
        String secret,
        String provisioningUri,
        String qrCodeDataUri) {
}
