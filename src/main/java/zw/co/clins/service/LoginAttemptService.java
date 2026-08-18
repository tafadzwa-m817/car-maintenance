package zw.co.clins.service;

import zw.co.clins.entity.User;
import zw.co.clins.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;

/**
 * Login bookkeeping kept in its own bean so each update commits independently of
 * the authentication attempt. A failed login must persist its counter even though
 * the attempt itself ends in an exception, which a shared transaction would undo.
 */
@Service
public class LoginAttemptService {

    private static final Logger log = LoggerFactory.getLogger(LoginAttemptService.class);

    private final UserRepository userRepository;
    private final AuditService auditService;
    private final int maxFailedLogins;
    private final int lockoutMinutes;

    public LoginAttemptService(UserRepository userRepository,
                               AuditService auditService,
                               @Value("${app.security.max-failed-logins:5}") int maxFailedLogins,
                               @Value("${app.security.lockout-minutes:15}") int lockoutMinutes) {
        this.userRepository = userRepository;
        this.auditService = auditService;
        this.maxFailedLogins = maxFailedLogins;
        this.lockoutMinutes = lockoutMinutes;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordSuccess(Long userId) {
        userRepository.findById(userId).ifPresent(user -> {
            user.setFailedLoginAttempts(0);
            user.setLockedUntil(null);
            user.setLastLoginAt(Instant.now());
            userRepository.save(user);
        });
    }

    /**
     * Counts a bad password against the account and locks it past the threshold.
     * Unknown usernames are ignored so this cannot be used to enumerate accounts.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordFailure(String username) {
        User user = userRepository.findByUsername(username).orElse(null);
        if (user == null) {
            return;
        }

        int attempts = user.getFailedLoginAttempts() + 1;
        user.setFailedLoginAttempts(attempts);

        if (attempts >= maxFailedLogins) {
            user.setLockedUntil(Instant.now().plus(Duration.ofMinutes(lockoutMinutes)));
            user.setFailedLoginAttempts(0);
            log.warn("Locked account {} after {} failed logins", username, maxFailedLogins);
            auditService.record("ACCOUNT_LOCKED", "User", user.getId(),
                    maxFailedLogins + " failed logins; locked for " + lockoutMinutes + " minutes");
        }
        userRepository.save(user);
    }
}
