package zw.co.clins.integration;

import zw.co.clins.entity.Invoice;

/**
 * The seam between this system and a fiscal device or revenue-authority API.
 *
 * <p>Fiscalisation is jurisdiction-specific and, in Zimbabwe, requires credentials
 * and a certified device or an approved FDMS integration. Everything on this side
 * of the seam — the durable receipt record, retries, the verification details on
 * the PDF — is complete; supplying an implementation of this interface completes
 * the loop, exactly as the GPS and telemetry endpoints expect real hardware.
 */
public interface FiscalDeviceClient {

    /** Identifier of the device or channel receipts are submitted through. */
    String deviceId();

    /**
     * Submits an invoice for fiscalisation.
     *
     * @throws FiscalSubmissionException when the device rejects it or is unreachable
     */
    FiscalSubmission submit(Invoice invoice);

    /** What a device returns once it has recorded a receipt. */
    record FiscalSubmission(
            int fiscalDayNumber,
            long receiptNumber,
            long receiptGlobalNumber,
            String verificationCode,
            String verificationUrl) {
    }

    /** Raised when a submission is rejected or the device cannot be reached. */
    class FiscalSubmissionException extends RuntimeException {
        public FiscalSubmissionException(String message) {
            super(message);
        }

        public FiscalSubmissionException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
