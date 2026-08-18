package zw.co.clins.integration;

import zw.co.clins.entity.Invoice;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.util.HexFormat;
import java.util.concurrent.atomic.AtomicLong;

/**
 * The default fiscal channel: records receipts locally with deterministic
 * numbering and a verification hash, so the whole workflow — submit, retry, print
 * the code on the PDF — is exercisable without a certified device attached.
 *
 * <p>It is explicitly <em>not</em> a substitute for real fiscalisation. It is
 * ordered last, so adding any other {@link FiscalDeviceClient} bean takes
 * precedence over it without further configuration.
 */
@Component
@Order(Integer.MAX_VALUE)
public class LocalFiscalDeviceClient implements FiscalDeviceClient {

    private static final Logger log = LoggerFactory.getLogger(LocalFiscalDeviceClient.class);

    private final AtomicLong globalCounter = new AtomicLong(0);
    private final AtomicLong dailyCounter = new AtomicLong(0);
    private volatile LocalDate currentDay = LocalDate.now();

    private final String deviceId;
    private final String verificationBaseUrl;

    public LocalFiscalDeviceClient(
            @Value("${app.fiscal.device-id:LOCAL-0001}") String deviceId,
            @Value("${app.fiscal.verification-url:https://receipt.example/verify}") String verificationBaseUrl) {
        this.deviceId = deviceId;
        this.verificationBaseUrl = verificationBaseUrl;
        log.info("Fiscalisation is using the local device stub ({}). "
                + "Supply a FiscalDeviceClient bean to submit to a real device.", deviceId);
    }

    @Override
    public String deviceId() {
        return deviceId;
    }

    @Override
    public synchronized FiscalSubmission submit(Invoice invoice) {
        LocalDate today = LocalDate.now();
        if (!today.equals(currentDay)) {
            // A new fiscal day restarts the within-day counter.
            currentDay = today;
            dailyCounter.set(0);
        }

        long receiptNumber = dailyCounter.incrementAndGet();
        long globalNumber = globalCounter.incrementAndGet();
        int fiscalDay = today.getDayOfYear();

        String code = verificationCode(invoice, globalNumber);
        return new FiscalSubmission(fiscalDay, receiptNumber, globalNumber, code,
                verificationBaseUrl + "?code=" + code);
    }

    /** A stable, checkable signature over the values that identify the receipt. */
    private String verificationCode(Invoice invoice, long globalNumber) {
        String payload = deviceId + "|" + invoice.getId() + "|" + invoice.getTotal()
                + "|" + invoice.getCurrency() + "|" + globalNumber;
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(payload.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest).substring(0, 16).toUpperCase();
        } catch (NoSuchAlgorithmException e) {
            throw new FiscalSubmissionException("SHA-256 is unavailable on this JVM", e);
        }
    }
}
