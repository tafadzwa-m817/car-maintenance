package zw.co.clins.service;

import zw.co.clins.dto.UpdateProfileRequest;
import zw.co.clins.dto.UserResponse;
import zw.co.clins.entity.Role;
import zw.co.clins.entity.User;
import zw.co.clins.exception.BadRequestException;
import zw.co.clins.exception.ResourceNotFoundException;
import zw.co.clins.repository.UserRepository;
import zw.co.clins.security.SecurityUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final AuditService auditService;

    public UserService(UserRepository userRepository, AuditService auditService) {
        this.userRepository = userRepository;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<UserResponse> listAll() {
        return userRepository.findAll().stream().map(UserResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<UserResponse> listMechanics() {
        return userRepository.findByRolesContaining(Role.MECHANIC).stream()
                .map(UserResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<UserResponse> listManagers() {
        return userRepository.findByRolesContaining(Role.MANAGER).stream()
                .map(UserResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<UserResponse> listByRole(Role role) {
        return userRepository.findByRolesContaining(role).stream()
                .map(UserResponse::from).toList();
    }

    /** The caller edits their own name, email and email-notification preference. */
    @Transactional
    public UserResponse updateOwnProfile(UpdateProfileRequest request) {
        User user = find(SecurityUtils.currentUserId());

        if (request.email() != null && !request.email().equalsIgnoreCase(user.getEmail())) {
            if (userRepository.existsByEmail(request.email())) {
                throw new BadRequestException("Email is already registered");
            }
            auditService.record("PROFILE_EMAIL_CHANGED", "User", user.getId(),
                    user.getEmail() + " -> " + request.email());
            user.setEmail(request.email());
        }
        if (request.fullName() != null && !request.fullName().isBlank()) {
            user.setFullName(request.fullName());
        }
        if (request.phone() != null) {
            user.setPhone(request.phone().isBlank() ? null : request.phone().trim());
        }
        if (request.emailNotifications() != null) {
            user.setEmailNotifications(request.emailNotifications());
        }
        if (request.smsNotifications() != null) {
            user.setSmsNotifications(request.smsNotifications());
        }
        return UserResponse.from(userRepository.save(user));
    }

    @Transactional
    public UserResponse setRoles(Long id, Set<Role> roles) {
        User user = find(id);
        if (roles == null || roles.isEmpty()) {
            throw new BadRequestException("A user must have at least one role");
        }
        Set<Role> previous = new HashSet<>(user.getRoles());
        user.setRoles(new HashSet<>(roles));
        UserResponse saved = UserResponse.from(userRepository.save(user));

        auditService.record("ROLES_CHANGED", "User", id, previous + " -> " + roles);
        return saved;
    }

    @Transactional
    public UserResponse setEnabled(Long id, boolean enabled) {
        User user = find(id);
        user.setEnabled(enabled);
        UserResponse saved = UserResponse.from(userRepository.save(user));

        auditService.record(enabled ? "USER_ENABLED" : "USER_DISABLED", "User", id, user.getUsername());
        return saved;
    }

    private User find(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + id));
    }
}
