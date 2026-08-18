package zw.co.clins.integration;

/**
 * The seam to an SMS or WhatsApp provider. In-market, a text reaches a customer
 * far more reliably than email, so notifications can go out over both.
 */
public interface SmsGateway {

    /** Human-readable name of the channel, for logs and diagnostics. */
    String name();

    /**
     * Sends one message.
     *
     * @throws SmsDeliveryException when the provider rejects it or is unreachable
     */
    void send(String toPhoneNumber, String message);

    class SmsDeliveryException extends RuntimeException {
        public SmsDeliveryException(String message) {
            super(message);
        }

        public SmsDeliveryException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
