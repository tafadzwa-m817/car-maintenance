package zw.co.clins.controller;

import zw.co.clins.dto.AuthResponse;
import zw.co.clins.dto.ChangePasswordRequest;
import zw.co.clins.dto.ForgotPasswordRequest;
import zw.co.clins.dto.LoginRequest;
import zw.co.clins.dto.MfaLoginRequest;
import zw.co.clins.dto.RefreshRequest;
import zw.co.clins.dto.RegisterRequest;
import zw.co.clins.dto.ResetPasswordRequest;
import zw.co.clins.dto.TokenInfoResponse;
import zw.co.clins.dto.TotpSetupResponse;
import zw.co.clins.dto.TotpVerifyRequest;
import zw.co.clins.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@Tag(name = "Authentication", description = "Login, token refresh and password lifecycle")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    /**
     * Public self-registration: the caller chooses their own password and the
     * account is always a CUSTOMER. Privileged accounts are created by an admin
     * via POST /api/users, which sends an invitation instead.
     */
    @PostMapping("/register")
    public ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.register(request));
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok(authService.login(request));
    }

    @PostMapping("/refresh")
    @Operation(summary = "Exchange a refresh token for a new token pair")
    public ResponseEntity<AuthResponse> refresh(@Valid @RequestBody RefreshRequest request) {
        return ResponseEntity.ok(authService.refresh(request.refreshToken()));
    }

    @PostMapping("/logout")
    @Operation(summary = "Revoke a refresh token")
    public ResponseEntity<Void> logout(@Valid @RequestBody RefreshRequest request) {
        authService.logout(request.refreshToken());
        return ResponseEntity.noContent().build();
    }

    /**
     * Always reports success, whether or not the account exists, so the endpoint
     * cannot be used to discover which usernames or addresses are registered.
     */
    @PostMapping("/forgot-password")
    @Operation(summary = "Email a password reset link")
    public Map<String, String> forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
        authService.forgotPassword(request.usernameOrEmail());
        return Map.of("message", "If that account exists, a reset link has been sent.");
    }

    /**
     * Checks a set-password link before the user types anything, so the screen can
     * word itself for an invitation or a reset. Reports invalid rather than
     * erroring, and never reveals more than the account holder's display name.
     */
    @GetMapping("/token-info")
    @Operation(summary = "Describe a set-password link")
    public TokenInfoResponse tokenInfo(@RequestParam String token) {
        return authService.tokenInfo(token);
    }

    /** Used for both activating a new account and resetting a forgotten password. */
    @PostMapping("/reset-password")
    @Operation(summary = "Choose a password using an invitation or reset link")
    public Map<String, String> resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        authService.resetPassword(request);
        return Map.of("message", "Your password has been set. Please sign in.");
    }

    /**
     * Completes a sign-in that was held for a second factor. Public, because the
     * caller has no session yet — the challenge token is what authorises it.
     */
    @PostMapping("/2fa/verify")
    @Operation(summary = "Finish signing in with a code from your authenticator")
    public AuthResponse verifyMfa(@Valid @RequestBody MfaLoginRequest request) {
        return authService.verifyMfa(request);
    }

    /** Enrolment endpoints below require an authenticated caller. */
    @PostMapping("/2fa/setup")
    @Operation(summary = "Start enrolling an authenticator; the secret is returned once")
    public TotpSetupResponse setupMfa() {
        return authService.beginTotpEnrolment();
    }

    @PostMapping("/2fa/enable")
    @Operation(summary = "Confirm enrolment with a code, switching two-factor on")
    public Map<String, String> enableMfa(@Valid @RequestBody TotpVerifyRequest request) {
        authService.confirmTotpEnrolment(request.code());
        return Map.of("message", "Two-factor authentication is on.");
    }

    @PostMapping("/2fa/disable")
    @Operation(summary = "Switch two-factor off; requires a current code")
    public Map<String, String> disableMfa(@Valid @RequestBody TotpVerifyRequest request) {
        authService.disableTotp(request.code());
        return Map.of("message", "Two-factor authentication is off.");
    }

    /** Requires an authenticated caller; changes their own password. */
    @PostMapping("/change-password")
    @Operation(summary = "Change your own password")
    public Map<String, String> changePassword(@Valid @RequestBody ChangePasswordRequest request) {
        authService.changePassword(request);
        return Map.of("message", "Your password has been changed. Please sign in again.");
    }
}
