package zw.co.clins.service;

import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

/**
 * Sends outbound email. Delivery is best-effort and never fails the calling
 * operation: when {@code spring.mail.host} is unset no {@link JavaMailSender}
 * bean exists, and messages are logged instead of sent, so the app runs
 * unchanged in development.
 */
@Service
public class MailService {

    private static final Logger log = LoggerFactory.getLogger(MailService.class);

    private final ObjectProvider<JavaMailSender> mailSenderProvider;
    private final boolean enabled;
    private final String from;

    public MailService(ObjectProvider<JavaMailSender> mailSenderProvider,
                       @Value("${app.mail.enabled:true}") boolean enabled,
                       @Value("${app.mail.from:no-reply@carmaintenance.local}") String from) {
        this.mailSenderProvider = mailSenderProvider;
        this.enabled = enabled;
        this.from = from;
    }

    /** True when a real mail transport is configured and enabled. */
    public boolean isDeliveryConfigured() {
        return enabled && mailSenderProvider.getIfAvailable() != null;
    }

    @Async
    public void send(String to, String subject, String body) {
        send(to, subject, body, null, null, null);
    }

    /**
     * Sends a message, optionally with a single attachment.
     *
     * @param attachment     raw bytes, or null for a plain message
     * @param attachmentName file name shown to the recipient
     * @param contentType    MIME type of the attachment
     */
    @Async
    public void send(String to, String subject, String body,
                     byte[] attachment, String attachmentName, String contentType) {
        if (to == null || to.isBlank()) {
            return;
        }

        JavaMailSender sender = enabled ? mailSenderProvider.getIfAvailable() : null;
        if (sender == null) {
            log.info("[mail disabled] to={} subject={}{}", to, subject,
                    attachmentName != null ? " attachment=" + attachmentName : "");
            return;
        }

        try {
            MimeMessage message = sender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, attachment != null, "UTF-8");
            helper.setFrom(from);
            helper.setTo(to);
            helper.setSubject(subject);
            helper.setText(body, false);
            if (attachment != null) {
                helper.addAttachment(attachmentName, new ByteArrayResource(attachment), contentType);
            }
            sender.send(message);
            log.debug("Sent mail to {} ({})", to, subject);
        } catch (Exception ex) {
            // Never let a mail failure break the business operation that triggered it.
            log.warn("Failed to send mail to {} ({}): {}", to, subject, ex.getMessage());
        }
    }
}
