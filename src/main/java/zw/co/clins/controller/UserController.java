package zw.co.clins.controller;

import zw.co.clins.dto.CreateUserRequest;
import zw.co.clins.dto.UpdateProfileRequest;
import zw.co.clins.dto.UserResponse;
import zw.co.clins.entity.Role;
import zw.co.clins.security.SecurityUtils;
import zw.co.clins.service.AuthService;
import zw.co.clins.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.Set;

@RestController
@RequestMapping("/api/users")
@Tag(name = "Users", description = "Accounts, roles and self-service profile settings")
public class UserController {

    private final UserService userService;
    private final AuthService authService;

    public UserController(UserService userService, AuthService authService) {
        this.userService = userService;
        this.authService = authService;
    }

    /** The caller's own profile. */
    @GetMapping("/me")
    public UserResponse me() {
        return UserResponse.from(SecurityUtils.currentPrincipal().getUser());
    }

    /** Self-service edits: display name, email address and email notifications. */
    @PutMapping("/me")
    @Operation(summary = "Update your own profile")
    public UserResponse updateMe(@Valid @RequestBody UpdateProfileRequest request) {
        return userService.updateOwnProfile(request);
    }

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public List<UserResponse> listAll() {
        return userService.listAll();
    }

    /** Managers and admins need the mechanic roster to assign jobs. */
    @GetMapping("/mechanics")
    @PreAuthorize("hasAnyRole('MANAGER', 'ADMIN')")
    public List<UserResponse> listMechanics() {
        return userService.listMechanics();
    }

    /** Manage Managers: list all users holding the MANAGER role. */
    @GetMapping("/managers")
    @PreAuthorize("hasRole('ADMIN')")
    public List<UserResponse> listManagers() {
        return userService.listManagers();
    }

    /** Replace a user's roles (e.g. promote to MANAGER). */
    @PutMapping("/{id}/roles")
    @PreAuthorize("hasRole('ADMIN')")
    public UserResponse setRoles(@PathVariable Long id, @RequestBody Set<Role> roles) {
        return userService.setRoles(id, roles);
    }

    /**
     * Admin-only account creation with an arbitrary role. No password is set here:
     * the new user is emailed an invitation and chooses their own, so an
     * administrator never knows another person's password.
     */
    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Create an account and email the owner an invitation to set their password")
    public ResponseEntity<UserResponse> create(@Valid @RequestBody CreateUserRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.createByAdmin(request));
    }

    @PostMapping("/{id}/resend-invitation")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Send a fresh invitation link, e.g. after the first one expired")
    public Map<String, String> resendInvitation(@PathVariable Long id) {
        authService.resendInvitation(id);
        return Map.of("message", "Invitation sent.");
    }

    @PutMapping("/{id}/enabled")
    @PreAuthorize("hasRole('ADMIN')")
    public UserResponse setEnabled(@PathVariable Long id, @RequestParam boolean value) {
        return userService.setEnabled(id, value);
    }

    /**
     * Invalidates the user's current password and emails them a link to choose a
     * new one. Nothing is returned for the administrator to pass on — they never
     * see the password.
     */
    @PostMapping("/{id}/reset-password")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Invalidate a user's password and email them a reset link")
    public Map<String, String> resetPassword(@PathVariable Long id) {
        authService.adminResetPassword(id);
        return Map.of("message", "The password was invalidated and a reset link sent to the user.");
    }

    @PostMapping("/{id}/reset-2fa")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Clear two-factor for someone who lost their authenticator")
    public Map<String, String> resetTwoFactor(@PathVariable Long id) {
        authService.resetTotp(id);
        return Map.of("message", "Two-factor was cleared; the user must enrol again.");
    }

    @PostMapping("/{id}/unlock")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Clear a lockout caused by failed sign-in attempts")
    public ResponseEntity<Void> unlock(@PathVariable Long id) {
        authService.unlock(id);
        return ResponseEntity.noContent().build();
    }
}
