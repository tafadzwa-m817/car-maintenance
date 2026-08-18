package zw.co.clins.service;

import zw.co.clins.dto.AuthResponse;
import zw.co.clins.dto.ChangePasswordRequest;
import zw.co.clins.dto.CreateUserRequest;
import zw.co.clins.dto.LoginRequest;
import zw.co.clins.dto.RegisterRequest;
import zw.co.clins.dto.ResetPasswordRequest;
import zw.co.clins.dto.MfaLoginRequest;
import zw.co.clins.dto.TokenInfoResponse;
import zw.co.clins.dto.TotpSetupResponse;
import zw.co.clins.dto.UserResponse;
import zw.co.clins.entity.PasswordResetToken;
import zw.co.clins.entity.RefreshToken;
import zw.co.clins.entity.Role;
import zw.co.clins.entity.TokenPurpose;
import zw.co.clins.entity.User;
import zw.co.clins.exception.BadRequestException;
import zw.co.clins.exception.ResourceNotFoundException;
import zw.co.clins.repository.PasswordResetTokenRepository;
import zw.co.clins.repository.RefreshTokenRepository;
import zw.co.clins.repository.UserRepository;
import zw.co.clins.security.JwtService;
import zw.co.clins.security.SecurityUtils;
import zw.co.clins.security.TotpService;
import zw.co.clins.security.UserPrincipal;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    /** Marks a stored token as a second-factor challenge rather than a session. */
    private static final String MFA_PREFIX = "mfa_";

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordResetTokenRepository resetTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final MailService mailService;
    private final AuditService auditService;
    private final LoginAttemptService loginAttemptService;
    private final TotpService totpService;
    private final QrCodeService qrCodeService;

    private final long accessExpirationMs;
    private final long refreshExpirationMs;
    private final int resetTokenMinutes;
    private final int invitationDays;
    private final int mfaChallengeMinutes;
    private final boolean requireTotpForAdmins;
    private final String frontendBaseUrl;

    public AuthService(UserRepository userRepository,
                       RefreshTokenRepository refreshTokenRepository,
                       PasswordResetTokenRepository resetTokenRepository,
                       PasswordEncoder passwordEncoder,
                       AuthenticationManager authenticationManager,
                       JwtService jwtService,
                       MailService mailService,
                       AuditService auditService,
                       LoginAttemptService loginAttemptService,
                       TotpService totpService,
                       QrCodeService qrCodeService,
                       @Value("${app.jwt.expiration-ms}") long accessExpirationMs,
                       @Value("${app.jwt.refresh-expiration-ms:2592000000}") long refreshExpirationMs,
                       @Value("${app.security.reset-token-minutes:30}") int resetTokenMinutes,
                       @Value("${app.security.invitation-days:7}") int invitationDays,
                       @Value("${app.security.totp.challenge-minutes:5}") int mfaChallengeMinutes,
                       @Value("${app.security.totp.require-for-admins:false}") boolean requireTotpForAdmins,
                       @Value("${app.frontend.base-url:http://localhost:5173}") String frontendBaseUrl) {
        this.userRepository = userRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.resetTokenRepository = resetTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
        this.mailService = mailService;
        this.auditService = auditService;
        this.loginAttemptService = loginAttemptService;
        this.totpService = totpService;
        this.qrCodeService = qrCodeService;
        this.accessExpirationMs = accessExpirationMs;
        this.refreshExpirationMs = refreshExpirationMs;
        this.resetTokenMinutes = resetTokenMinutes;
        this.invitationDays = invitationDays;
        this.mfaChallengeMinutes = mfaChallengeMinutes;
        this.requireTotpForAdmins = requireTotpForAdmins;
        this.frontendBaseUrl = frontendBaseUrl;
    }

    /**
     * Public self-registration. The caller chooses their own password here, and
     * the account is always a CUSTOMER — an elevated role can only come from an
     * administrator, through {@link #createByAdmin}.
     */
    @Transactional
    public AuthResponse register(RegisterRequest request) {
        requireAvailable(request.username(), request.email());

        User user = new User();
        user.setUsername(request.username());
        user.setEmail(request.email());
        user.setFullName(request.fullName());
        user.setPassword(passwordEncoder.encode(request.password()));
        user.setRoles(Set.of(Role.CUSTOMER));

        userRepository.save(user);
        auditService.record("USER_REGISTERED", "User", user.getId(),
                user.getUsername() + " self-registered as CUSTOMER");
        return issueTokens(user);
    }

    /**
     * An administrator creates an account for someone else. No password is set:
     * the account gets an unguessable placeholder that nothing can authenticate
     * against, and the new user is emailed an invitation to choose their own.
     *
     * <p>This is why the method returns a {@link UserResponse} rather than tokens
     * — the administrator must not walk away holding a session for the account
     * they just created.
     */
    @Transactional
    public UserResponse createByAdmin(CreateUserRequest request) {
        requireAvailable(request.username(), request.email());

        User user = new User();
        user.setUsername(request.username());
        user.setEmail(request.email());
        user.setFullName(request.fullName());
        user.setRoles(Set.of(request.role()));
        user.setBranchId(request.branchId());
        // A random value nobody holds: the account cannot be signed into until the
        // owner sets a password through their invitation link.
        user.setPassword(passwordEncoder.encode(UUID.randomUUID().toString()));
        user.setMustChangePassword(true);
        userRepository.save(user);

        issuePasswordLink(user, TokenPurpose.INVITATION);

        auditService.record("USER_CREATED_BY_ADMIN", "User", user.getId(),
                user.getUsername() + " as " + request.role() + "; invitation sent to " + user.getEmail());
        return UserResponse.from(user);
    }

    /** Issues a fresh invitation, e.g. when the first email was missed or expired. */
    @Transactional
    public void resendInvitation(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + userId));

        issuePasswordLink(user, TokenPurpose.INVITATION);
        auditService.record("INVITATION_RESENT", "User", userId, "sent to " + user.getEmail());
    }

    private void requireAvailable(String username, String email) {
        if (userRepository.existsByUsername(username)) {
            throw new BadRequestException("Username is already taken");
        }
        if (userRepository.existsByEmail(email)) {
            throw new BadRequestException("Email is already registered");
        }
    }

    /**
     * Authenticates and issues an access + refresh token pair. Repeated failures
     * lock the account for a cooling-off period, which Spring Security enforces on
     * the next attempt through {@code UserPrincipal.isAccountNonLocked()}.
     *
     * <p>Deliberately not transactional: a failed attempt throws, and the failure
     * counter must survive that. {@link LoginAttemptService} commits it separately.
     */
    public AuthResponse login(LoginRequest request) {
        try {
            Authentication authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(request.username(), request.password()));

            UserPrincipal principal = (UserPrincipal) authentication.getPrincipal();
            User user = userRepository.findById(principal.getId())
                    .orElseThrow(() -> new ResourceNotFoundException("User not found"));

            loginAttemptService.recordSuccess(user.getId());

            if (user.isTotpEnabled()) {
                // The password was right, but no session is issued until the code is.
                return AuthResponse.mfaChallenge(user.getUsername(), issueMfaChallenge(user));
            }
            if (requireTotpForAdmins && user.getRoles().contains(Role.ADMIN)) {
                throw new BadRequestException(
                        "Two-factor authentication is required for administrators. "
                                + "Ask another administrator to reset your account so you can enrol.");
            }
            return issueTokens(user);
        } catch (BadCredentialsException ex) {
            loginAttemptService.recordFailure(request.username());
            throw ex;
        }
    }

    /**
     * Exchanges a refresh token for a new pair. The presented token is revoked and
     * linked to its replacement, so reuse of an old token is visible in the data.
     */
    @Transactional
    public AuthResponse refresh(String presentedToken) {
        // A half-finished sign-in must not be exchangeable for a full session.
        if (presentedToken.startsWith(MFA_PREFIX)) {
            throw new BadRequestException("Complete the second factor before refreshing");
        }

        RefreshToken stored = refreshTokenRepository.findByToken(presentedToken)
                .orElseThrow(() -> new BadRequestException("Invalid refresh token"));

        if (!stored.isUsable()) {
            // A revoked token being presented again suggests it leaked: cut the session.
            if (stored.isRevoked()) {
                revokeAllFor(stored.getUserId());
                auditService.record("REFRESH_TOKEN_REUSED", "User", stored.getUserId(),
                        "revoked all sessions after a reused refresh token");
            }
            throw new BadRequestException("Refresh token is expired or revoked");
        }

        User user = userRepository.findById(stored.getUserId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        if (!user.isEnabled()) {
            throw new BadRequestException("This account is disabled");
        }

        AuthResponse response = issueTokens(user);
        stored.setRevoked(true);
        stored.setReplacedByToken(response.refreshToken());
        refreshTokenRepository.save(stored);
        return response;
    }

    /** Revokes one refresh token; the access token expires on its own. */
    @Transactional
    public void logout(String presentedToken) {
        refreshTokenRepository.findByToken(presentedToken).ifPresent(token -> {
            token.setRevoked(true);
            refreshTokenRepository.save(token);
        });
    }

    /**
     * Starts a password reset. The response is deliberately identical whether or
     * not the account exists, so this cannot be used to enumerate users.
     */
    @Transactional
    public void forgotPassword(String usernameOrEmail) {
        Optional<User> found = userRepository.findByUsername(usernameOrEmail)
                .or(() -> userRepository.findByEmail(usernameOrEmail));

        if (found.isEmpty()) {
            log.info("Password reset requested for unknown identifier '{}'", usernameOrEmail);
            return;
        }

        User user = found.get();
        issuePasswordLink(user, TokenPurpose.RESET);
        auditService.record("PASSWORD_RESET_REQUESTED", "User", user.getId(), "reset link issued");
    }

    /**
     * Issues a single-use link and emails it. Any outstanding token for the user
     * is retired first, so only the newest link ever works.
     */
    private PasswordResetToken issuePasswordLink(User user, TokenPurpose purpose) {
        List<PasswordResetToken> outstanding = resetTokenRepository.findByUserIdAndUsedAtIsNull(user.getId());
        outstanding.forEach(t -> t.setUsedAt(Instant.now()));
        resetTokenRepository.saveAll(outstanding);

        boolean invitation = purpose == TokenPurpose.INVITATION;

        PasswordResetToken token = new PasswordResetToken();
        token.setToken(UUID.randomUUID().toString());
        token.setUserId(user.getId());
        token.setPurpose(purpose);
        token.setExpiresAt(Instant.now().plus(invitation
                ? Duration.ofDays(invitationDays)
                : Duration.ofMinutes(resetTokenMinutes)));
        resetTokenRepository.save(token);

        String link = frontendBaseUrl + "/set-password?token=" + token.getToken();
        String validFor = invitation
                ? invitationDays + " day" + (invitationDays == 1 ? "" : "s")
                : resetTokenMinutes + " minutes";

        mailService.send(user.getEmail(),
                invitation ? "Set up your account" : "Reset your password",
                invitation
                        ? "Hi " + user.getFullName() + ",\n\n"
                        + "An account has been created for you on the Car Maintenance System.\n"
                        + "Use the link below to choose your password and sign in. "
                        + "It expires in " + validFor + ".\n\n"
                        + link + "\n\n"
                        + "Your username is: " + user.getUsername()
                        : "Hi " + user.getFullName() + ",\n\n"
                        + "Use the link below to choose a new password. It expires in "
                        + validFor + ".\n\n"
                        + link + "\n\n"
                        + "If you did not request this, you can safely ignore this email.");

        return token;
    }

    /**
     * Describes a link so the set-password screen can validate it up front and
     * word itself for an invitation or a reset. An unknown or spent token simply
     * reports itself invalid rather than erroring, and reveals nothing.
     */
    @Transactional(readOnly = true)
    public TokenInfoResponse tokenInfo(String token) {
        return resetTokenRepository.findByToken(token)
                .filter(PasswordResetToken::isUsable)
                .flatMap(t -> userRepository.findById(t.getUserId())
                        .map(user -> new TokenInfoResponse(true, t.getPurpose(), user.getFullName())))
                .orElseGet(TokenInfoResponse::invalid);
    }

    /**
     * The user sets their own password from a link. Serves both an invitation to a
     * new account and a reset of an existing one. The token is single-use and every
     * session is cut, so a leaked link cannot be replayed.
     */
    @Transactional
    public void resetPassword(ResetPasswordRequest request) {
        PasswordResetToken token = resetTokenRepository.findByToken(request.token())
                .orElseThrow(() -> new BadRequestException("This link is not valid"));

        if (!token.isUsable()) {
            throw new BadRequestException("This link has already been used or has expired");
        }

        User user = userRepository.findById(token.getUserId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        user.setPassword(passwordEncoder.encode(request.newPassword()));
        user.setMustChangePassword(false);
        user.setFailedLoginAttempts(0);
        user.setLockedUntil(null);
        userRepository.save(user);

        token.setUsedAt(Instant.now());
        resetTokenRepository.save(token);

        revokeAllFor(user.getId());
        auditService.record(
                token.getPurpose() == TokenPurpose.INVITATION ? "ACCOUNT_ACTIVATED" : "PASSWORD_RESET_COMPLETED",
                "User", user.getId(),
                "password set by the account holder; all sessions revoked");
    }

    /** Changes the signed-in user's own password after re-checking the current one. */
    @Transactional
    public void changePassword(ChangePasswordRequest request) {
        User user = userRepository.findById(SecurityUtils.currentUserId())
                .orElseThrow(() -> new ResourceNotFoundException("Current user not found"));

        if (!passwordEncoder.matches(request.currentPassword(), user.getPassword())) {
            throw new BadRequestException("Current password is incorrect");
        }
        if (passwordEncoder.matches(request.newPassword(), user.getPassword())) {
            throw new BadRequestException("The new password must differ from the current one");
        }

        user.setPassword(passwordEncoder.encode(request.newPassword()));
        user.setMustChangePassword(false);
        userRepository.save(user);

        revokeAllFor(user.getId());
        auditService.record("PASSWORD_CHANGED", "User", user.getId(), "changed by the account holder");
    }

    /**
     * Admin-initiated reset. The existing password is invalidated and the account
     * holder is emailed a link to choose a new one themselves — no temporary
     * password is generated, and nothing is returned for the admin to pass on.
     */
    @Transactional
    public void adminResetPassword(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + userId));

        // Replace the hash with a value nobody holds, so the old password stops
        // working the moment the reset is requested.
        user.setPassword(passwordEncoder.encode(UUID.randomUUID().toString()));
        user.setMustChangePassword(true);
        user.setFailedLoginAttempts(0);
        user.setLockedUntil(null);
        userRepository.save(user);

        revokeAllFor(userId);
        issuePasswordLink(user, TokenPurpose.RESET);

        auditService.record("PASSWORD_RESET_BY_ADMIN", "User", userId,
                "existing password invalidated; reset link sent to " + user.getEmail());
    }

    /** Clears a lockout early. */
    @Transactional
    public void unlock(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + userId));
        user.setLockedUntil(null);
        user.setFailedLoginAttempts(0);
        userRepository.save(user);
        auditService.record("ACCOUNT_UNLOCKED", "User", userId, "lockout cleared by an administrator");
    }

    /** Drops expired tokens; called on a daily timer. */
    @Transactional
    public void purgeExpiredTokens() {
        Instant now = Instant.now();
        refreshTokenRepository.deleteByExpiresAtBefore(now);
        resetTokenRepository.deleteByExpiresAtBefore(now);
    }


    // --- two-factor authentication -----------------------------------------

    /**
     * A short-lived, single-use ticket proving the password step already passed.
     * Stored as a revocable refresh token so it inherits the same rotation and
     * cleanup, but it is useless on its own — only /2fa/verify accepts it.
     */
    private String issueMfaChallenge(User user) {
        RefreshToken challenge = new RefreshToken();
        challenge.setToken(MFA_PREFIX + UUID.randomUUID());
        challenge.setUserId(user.getId());
        challenge.setExpiresAt(Instant.now().plus(Duration.ofMinutes(mfaChallengeMinutes)));
        refreshTokenRepository.save(challenge);
        return challenge.getToken();
    }

    /** Completes a sign-in that was held for a second factor. */
    @Transactional
    public AuthResponse verifyMfa(MfaLoginRequest request) {
        if (!request.mfaToken().startsWith(MFA_PREFIX)) {
            throw new BadRequestException("That is not a valid sign-in challenge");
        }

        RefreshToken challenge = refreshTokenRepository.findByToken(request.mfaToken())
                .orElseThrow(() -> new BadRequestException("That sign-in challenge is not valid"));

        if (!challenge.isUsable()) {
            throw new BadRequestException("That sign-in challenge has expired. Please sign in again.");
        }

        User user = userRepository.findById(challenge.getUserId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        if (!totpService.verify(user.getTotpSecret(), request.code())) {
            // A wrong code counts against the account like a wrong password does.
            loginAttemptService.recordFailure(user.getUsername());
            throw new BadCredentialsException("That code is not correct");
        }

        // Single use: the challenge is spent whether or not anything else follows.
        challenge.setRevoked(true);
        refreshTokenRepository.save(challenge);

        auditService.record("MFA_VERIFIED", "User", user.getId(), "second factor accepted");
        return issueTokens(user);
    }

    /**
     * Begins enrolment: generates a secret and returns it once, with the QR an
     * authenticator app scans. Two-factor is not switched on until a code proves
     * the app actually holds the secret.
     */
    @Transactional
    public TotpSetupResponse beginTotpEnrolment() {
        User user = userRepository.findById(SecurityUtils.currentUserId())
                .orElseThrow(() -> new ResourceNotFoundException("Current user not found"));

        if (user.isTotpEnabled()) {
            throw new BadRequestException(
                    "Two-factor authentication is already on. Turn it off before enrolling again.");
        }

        String secret = totpService.generateSecret();
        user.setTotpSecret(secret);
        user.setTotpEnabled(false);
        userRepository.save(user);

        String uri = totpService.provisioningUri(secret, user.getUsername());
        return new TotpSetupResponse(secret, uri, qrCodeService.dataUri(uri, 240));
    }

    /** Confirms enrolment with a code from the app, and switches two-factor on. */
    @Transactional
    public void confirmTotpEnrolment(String code) {
        User user = userRepository.findById(SecurityUtils.currentUserId())
                .orElseThrow(() -> new ResourceNotFoundException("Current user not found"));

        if (user.getTotpSecret() == null) {
            throw new BadRequestException("Start enrolment before confirming it");
        }
        if (!totpService.verify(user.getTotpSecret(), code)) {
            throw new BadRequestException("That code is not correct. Check your app's clock and try again.");
        }

        user.setTotpEnabled(true);
        userRepository.save(user);
        auditService.record("MFA_ENABLED", "User", user.getId(), "two-factor authentication switched on");
    }

    /** Turns two-factor off. Requires a current code, so a borrowed session cannot. */
    @Transactional
    public void disableTotp(String code) {
        User user = userRepository.findById(SecurityUtils.currentUserId())
                .orElseThrow(() -> new ResourceNotFoundException("Current user not found"));

        if (!user.isTotpEnabled()) {
            throw new BadRequestException("Two-factor authentication is not on");
        }
        if (!totpService.verify(user.getTotpSecret(), code)) {
            throw new BadRequestException("That code is not correct");
        }

        user.setTotpEnabled(false);
        user.setTotpSecret(null);
        userRepository.save(user);
        auditService.record("MFA_DISABLED", "User", user.getId(), "two-factor authentication switched off");
    }

    /**
     * Administrative reset for someone who lost their authenticator. Clears the
     * factor so they can sign in with their password and enrol again.
     */
    @Transactional
    public void resetTotp(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + userId));

        user.setTotpEnabled(false);
        user.setTotpSecret(null);
        userRepository.save(user);
        revokeAllFor(userId);

        auditService.record("MFA_RESET_BY_ADMIN", "User", userId,
                "two-factor cleared; the user must enrol again");
    }

    private void revokeAllFor(Long userId) {
        List<RefreshToken> active = refreshTokenRepository.findByUserIdAndRevokedFalse(userId);
        active.forEach(t -> t.setRevoked(true));
        refreshTokenRepository.saveAll(active);
    }

    private AuthResponse issueTokens(User user) {
        String accessToken = jwtService.generateToken(new UserPrincipal(user));

        RefreshToken refresh = new RefreshToken();
        refresh.setToken(UUID.randomUUID().toString());
        refresh.setUserId(user.getId());
        refresh.setExpiresAt(Instant.now().plusMillis(refreshExpirationMs));
        refreshTokenRepository.save(refresh);

        return AuthResponse.session(accessToken, refresh.getToken(), accessExpirationMs / 1000,
                user.getUsername(), user.getFullName(), user.getRoles(), user.isMustChangePassword());
    }
}
