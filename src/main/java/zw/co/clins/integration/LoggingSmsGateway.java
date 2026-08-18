package zw.co.clins.integration;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * The default channel: writes messages to the log instead of sending them, so the
 * whole notification path is exercisable without a provider account. Ordered last,
 * so any real gateway bean takes precedence automatically.
 */
@Component
@Order(Integer.MAX_VALUE)
public class LoggingSmsGateway implements SmsGateway {

    private static final Logger log = LoggerFactory.getLogger(LoggingSmsGateway.class);

    @Override
    public String name() {
        return "log";
    }

    @Override
    public void send(String toPhoneNumber, String message) {
        log.info("[sms not configured] to={} message={}", toPhoneNumber, message);
    }
}
