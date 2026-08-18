package zw.co.clins.service;

import zw.co.clins.integration.SmsGateway;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Outbound text messaging. Like email, delivery is best-effort: a provider outage
 * is logged and never fails the operation that triggered the message.
 */
@Service
public class SmsService {

    private static final Logger log = LoggerFactory.getLogger(SmsService.class);

    /** Providers reject anything much longer, so messages are trimmed to one part. */
    private static final int MAX_LENGTH = 320;

    private final SmsGateway gateway;

    /**
     * @param gateways every registered gateway; the first is used. The logging
     *                 stub is ordered last, so a configured provider wins.
     */
    public SmsService(List<SmsGateway> gateways) {
        this.gateway = gateways.get(0);
        log.info("SMS channel: {}", gateway.name());
    }

    public boolean isDeliveryConfigured() {
        return !"log".equals(gateway.name());
    }

    @Async
    public void send(String phoneNumber, String message) {
        if (phoneNumber == null || phoneNumber.isBlank() || message == null) {
            return;
        }
        try {
            gateway.send(phoneNumber.trim(), truncate(message));
        } catch (RuntimeException ex) {
            log.warn("Failed to send SMS to {}: {}", phoneNumber, ex.getMessage());
        }
    }

    private String truncate(String message) {
        String collapsed = message.replaceAll("\\s+", " ").trim();
        return collapsed.length() <= MAX_LENGTH
                ? collapsed
                : collapsed.substring(0, MAX_LENGTH - 1) + "…";
    }
}
