package zw.co.clins;

import zw.co.clins.dto.AuthResponse;
import zw.co.clins.dto.ChangePasswordRequest;
import zw.co.clins.dto.CreateUserRequest;
import zw.co.clins.dto.LoginRequest;
import zw.co.clins.dto.RegisterRequest;
import zw.co.clins.dto.ResetPasswordRequest;
import zw.co.clins.dto.TokenInfoResponse;
import zw.co.clins.dto.UserResponse;
import zw.co.clins.entity.Role;
import zw.co.clins.entity.TokenPurpose;
import zw.co.clins.entity.User;
import zw.co.clins.exception.BadRequestException;
import zw.co.clins.repository.PasswordResetTokenRepository;
import zw.co.clins.repository.UserRepository;
import zw.co.clins.service.AuthService;
import zw.co.clins.support.TestAuth;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.LockedException;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Token rotation, lockout and the password lifecycle. Each test registers its
 * own account so a lockout in one cannot bleed into another.
 */
@SpringBootTest
@ActiveProfiles("test")
class AuthLifecycleTest {

    @Autowired
    private AuthService authService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordResetTokenRepository resetTokenRepository;

    @AfterEach
    void signOut() {
        TestAuth.clear();
    }

    private static final String PASSWORD = "self-chosen-pass";

    private String uniqueName(String prefix) {
        return prefix + (System.nanoTime() % 1_000_000);
    }

    private AuthResponse registerFresh(String username) {
        return authService.register(new RegisterRequest(
                username, username + "@example.test", PASSWORD, "Test Person"));
    }

    @Test
    @DisplayName("self-registration returns a token pair and forces the CUSTOMER role")
    void registrationIssuesTokens() {
        String username = uniqueName("reg");
        AuthResponse response = registerFresh(username);

        assertThat(response.token()).isNotBlank();
        assertThat(response.refreshToken()).isNotBlank();
        assertThat(response.expiresInSeconds()).isPositive();
        assertThat(response.roles()).containsExactly(Role.CUSTOMER);
        assertThat(response.mustChangePassword()).isFalse();
    }

    @Test
    @DisplayName("an admin-created account holds its role but has no usable password yet")
    void adminCreatedAccountsStartWithoutAPassword() {
        String username = uniqueName("mgr");
        UserResponse created = authService.createByAdmin(new CreateUserRequest(
                username, username + "@example.test", "New Manager", Role.MANAGER, null));

        assertThat(created.roles()).containsExactly(Role.MANAGER);
        assertThat(created.mustChangePassword()).isTrue();

        // An invitation is waiting, and the placeholder hash authenticates nothing.
        User user = userRepository.findByUsername(username).orElseThrow();
        assertThat(resetTokenRepository.findByUserIdAndUsedAtIsNull(user.getId()))
                .singleElement()
                .satisfies(token -> assertThat(token.getPurpose()).isEqualTo(TokenPurpose.INVITATION));

        assertThatThrownBy(() -> authService.login(new LoginRequest(username, PASSWORD)))
                .isInstanceOf(BadCredentialsException.class);
    }

    @Test
    @DisplayName("the invited user activates the account by choosing their own password")
    void invitedUserSetsTheirOwnPassword() {
        String username = uniqueName("inv");
        authService.createByAdmin(new CreateUserRequest(
                username, username + "@example.test", "Invited Person", Role.MECHANIC, null));

        Long userId = userRepository.findByUsername(username).orElseThrow().getId();
        String token = resetTokenRepository.findByUserIdAndUsedAtIsNull(userId).stream()
                .findFirst().orElseThrow().getToken();

        TokenInfoResponse info = authService.tokenInfo(token);
        assertThat(info.valid()).isTrue();
        assertThat(info.purpose()).isEqualTo(TokenPurpose.INVITATION);
        assertThat(info.fullName()).isEqualTo("Invited Person");

        authService.resetPassword(new ResetPasswordRequest(token, "chosen-by-me-1"));

        AuthResponse response = authService.login(new LoginRequest(username, "chosen-by-me-1"));
        assertThat(response.token()).isNotBlank();
        // Activating clears the forced-change flag, so the gate lifts.
        assertThat(response.mustChangePassword()).isFalse();
    }

    @Test
    @DisplayName("a spent or unknown link reports itself invalid rather than erroring")
    void tokenInfoOnABadLink() {
        assertThat(authService.tokenInfo("not-a-real-token").valid()).isFalse();
    }

    @Test
    @DisplayName("refreshing rotates the token and revokes the one presented")
    void refreshRotatesTheToken() {
        String username = uniqueName("rot");
        AuthResponse first = registerFresh(username);

        AuthResponse second = authService.refresh(first.refreshToken());
        assertThat(second.refreshToken()).isNotEqualTo(first.refreshToken());

        // The original is now spent and must not work a second time.
        assertThatThrownBy(() -> authService.refresh(first.refreshToken()))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    @DisplayName("reusing a revoked refresh token cuts every session for that user")
    void reuseRevokesEverySession() {
        String username = uniqueName("reuse");
        AuthResponse first = registerFresh(username);
        AuthResponse second = authService.refresh(first.refreshToken());

        // Replaying the spent token is treated as a leak.
        assertThatThrownBy(() -> authService.refresh(first.refreshToken()))
                .isInstanceOf(BadRequestException.class);

        assertThatThrownBy(() -> authService.refresh(second.refreshToken()))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("expired or revoked");
    }

    @Test
    @DisplayName("logging out revokes the refresh token")
    void logoutRevokesTheToken() {
        String username = uniqueName("out");
        AuthResponse response = registerFresh(username);

        authService.logout(response.refreshToken());

        assertThatThrownBy(() -> authService.refresh(response.refreshToken()))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    @DisplayName("repeated bad passwords lock the account for a cooling-off period")
    void repeatedFailuresLockTheAccount() {
        String username = uniqueName("lock");
        registerFresh(username);

        // The test profile locks after three consecutive failures.
        for (int attempt = 0; attempt < 3; attempt++) {
            assertThatThrownBy(() -> authService.login(new LoginRequest(username, "wrong-password")))
                    .isInstanceOf(BadCredentialsException.class);
        }

        User locked = userRepository.findByUsername(username).orElseThrow();
        assertThat(locked.isLocked()).isTrue();

        // Even the correct password is refused while the lockout stands.
        assertThatThrownBy(() -> authService.login(new LoginRequest(username, PASSWORD)))
                .isInstanceOf(LockedException.class);
    }

    @Test
    @DisplayName("an administrator can clear a lockout")
    void adminCanUnlock() {
        String username = uniqueName("unlock");
        registerFresh(username);

        for (int attempt = 0; attempt < 3; attempt++) {
            assertThatThrownBy(() -> authService.login(new LoginRequest(username, "wrong-password")))
                    .isInstanceOf(BadCredentialsException.class);
        }

        User locked = userRepository.findByUsername(username).orElseThrow();
        authService.unlock(locked.getId());

        AuthResponse response = authService.login(new LoginRequest(username, PASSWORD));
        assertThat(response.token()).isNotBlank();
    }

    @Test
    @DisplayName("a successful login clears the failure counter")
    void successResetsTheCounter() {
        String username = uniqueName("clear");
        registerFresh(username);

        assertThatThrownBy(() -> authService.login(new LoginRequest(username, "wrong-password")))
                .isInstanceOf(BadCredentialsException.class);
        assertThat(userRepository.findByUsername(username).orElseThrow().getFailedLoginAttempts())
                .isEqualTo(1);

        authService.login(new LoginRequest(username, PASSWORD));

        User after = userRepository.findByUsername(username).orElseThrow();
        assertThat(after.getFailedLoginAttempts()).isZero();
        assertThat(after.getLastLoginAt()).isNotNull();
    }

    @Test
    @DisplayName("a reset link sets a new password and can only be used once")
    void passwordResetIsSingleUse() {
        String username = uniqueName("reset");
        registerFresh(username);
        Long userId = userRepository.findByUsername(username).orElseThrow().getId();

        authService.forgotPassword(username);

        String token = resetTokenRepository.findByUserIdAndUsedAtIsNull(userId).stream()
                .findFirst().orElseThrow().getToken();

        authService.resetPassword(new ResetPasswordRequest(token, "brand-new-pass"));
        assertThat(authService.login(new LoginRequest(username, "brand-new-pass")).token()).isNotBlank();

        assertThatThrownBy(() -> authService.resetPassword(
                new ResetPasswordRequest(token, "another-pass")))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("already been used");
    }

    @Test
    @DisplayName("forgot-password on an unknown identifier is a silent no-op")
    void forgotPasswordDoesNotLeakAccountExistence() {
        long before = resetTokenRepository.count();
        authService.forgotPassword("definitely-not-a-user@example.test");
        assertThat(resetTokenRepository.count()).isEqualTo(before);
    }

    @Test
    @DisplayName("changing your own password requires the current one")
    void changePasswordChecksTheCurrentPassword() {
        String username = uniqueName("chg");
        registerFresh(username);
        User user = userRepository.findByUsername(username).orElseThrow();
        TestAuth.authenticate(user);

        assertThatThrownBy(() -> authService.changePassword(
                new ChangePasswordRequest("not-my-password", "something-else")))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Current password is incorrect");

        assertThatThrownBy(() -> authService.changePassword(
                new ChangePasswordRequest(PASSWORD, PASSWORD)))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("must differ");

        authService.changePassword(new ChangePasswordRequest(PASSWORD, "a-better-password"));
        assertThat(authService.login(new LoginRequest(username, "a-better-password")).token()).isNotBlank();
    }

    @Test
    @DisplayName("an admin reset invalidates the old password and sends a link, never a new password")
    void adminResetSendsALinkRatherThanAPassword() {
        String username = uniqueName("adm");
        registerFresh(username);
        Long userId = userRepository.findByUsername(username).orElseThrow().getId();

        authService.adminResetPassword(userId);

        // The old password stops working immediately.
        assertThatThrownBy(() -> authService.login(new LoginRequest(username, PASSWORD)))
                .isInstanceOf(BadCredentialsException.class);

        assertThat(userRepository.findById(userId).orElseThrow().isMustChangePassword()).isTrue();

        String token = resetTokenRepository.findByUserIdAndUsedAtIsNull(userId).stream()
                .findFirst().orElseThrow().getToken();
        assertThat(authService.tokenInfo(token).purpose()).isEqualTo(TokenPurpose.RESET);

        // Only the account holder can get back in, by choosing a password themselves.
        authService.resetPassword(new ResetPasswordRequest(token, "back-in-again-1"));
        assertThat(authService.login(new LoginRequest(username, "back-in-again-1")).token()).isNotBlank();
    }
}
