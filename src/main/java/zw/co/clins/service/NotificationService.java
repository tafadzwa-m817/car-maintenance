package zw.co.clins.service;

import zw.co.clins.entity.Notification;
import zw.co.clins.entity.User;
import zw.co.clins.exception.ResourceNotFoundException;
import zw.co.clins.repository.NotificationRepository;
import zw.co.clins.repository.UserRepository;
import zw.co.clins.security.SecurityUtils;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

@Service
public class NotificationService {

    /**
     * Notification types worth an email. Chat is deliberately excluded — it is
     * high-volume and already live in the app.
     */
    private static final Set<Notification.Type> EMAILED_TYPES = EnumSet.of(
            Notification.Type.WORK_ORDER,
            Notification.Type.SCHEDULE,
            Notification.Type.STOCK,
            Notification.Type.SYSTEM);

    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;
    private final MailService mailService;
    private final SmsService smsService;

    public NotificationService(NotificationRepository notificationRepository,
                               UserRepository userRepository,
                               MailService mailService,
                               SmsService smsService) {
        this.notificationRepository = notificationRepository;
        this.userRepository = userRepository;
        this.mailService = mailService;
        this.smsService = smsService;
    }

    /**
     * Creates a notification for a recipient and, for the types that warrant it,
     * mirrors it to email. Safe to call from system/timer code.
     */
    @Transactional
    public Notification notify(Long recipientUserId, Notification.Type type,
                               String title, String message, Long relatedEntityId) {
        Notification n = new Notification();
        n.setRecipientUserId(recipientUserId);
        n.setType(type);
        n.setTitle(title);
        n.setMessage(message);
        n.setRelatedEntityId(relatedEntityId);
        Notification saved = notificationRepository.save(n);

        if (EMAILED_TYPES.contains(type)) {
            deliverExternally(recipientUserId, title, message);
        }
        return saved;
    }

    /** Mirrors an in-app notification to whichever channels the recipient wants. */
    private void deliverExternally(Long recipientUserId, String title, String message) {
        User recipient = userRepository.findById(recipientUserId).orElse(null);
        if (recipient == null) {
            return;
        }

        if (recipient.isEmailNotifications()
                && recipient.getEmail() != null && !recipient.getEmail().isBlank()) {
            mailService.send(recipient.getEmail(), title,
                    "Hi " + recipient.getFullName() + ",\n\n" + message
                            + "\n\nYou can turn these emails off in your account settings.");
        }

        // SMS costs money to send, so it is opt-in rather than opt-out.
        if (recipient.isSmsNotifications()
                && recipient.getPhone() != null && !recipient.getPhone().isBlank()) {
            smsService.send(recipient.getPhone(), title + ": " + message);
        }
    }

    @Transactional(readOnly = true)
    public List<Notification> listMine(boolean unreadOnly) {
        Long uid = SecurityUtils.currentUserId();
        return unreadOnly
                ? notificationRepository.findByRecipientUserIdAndReadFalseOrderByCreatedAtDesc(uid)
                : notificationRepository.findByRecipientUserIdOrderByCreatedAtDesc(uid);
    }

    @Transactional(readOnly = true)
    public long unreadCount() {
        return notificationRepository.countByRecipientUserIdAndReadFalse(SecurityUtils.currentUserId());
    }

    @Transactional
    public Notification markRead(Long id) {
        Notification n = notificationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Notification not found: " + id));
        if (!n.getRecipientUserId().equals(SecurityUtils.currentUserId())) {
            throw new AccessDeniedException("Not your notification");
        }
        n.setRead(true);
        return notificationRepository.save(n);
    }

    @Transactional
    public void markAllRead() {
        Long uid = SecurityUtils.currentUserId();
        List<Notification> unread = notificationRepository
                .findByRecipientUserIdAndReadFalseOrderByCreatedAtDesc(uid);
        unread.forEach(n -> n.setRead(true));
        notificationRepository.saveAll(unread);
    }
}
