package zw.co.clins.dto;

import zw.co.clins.entity.Role;
import zw.co.clins.entity.User;

import java.time.Instant;
import java.util.Set;

public record UserResponse(
        Long id,
        String username,
        String email,
        String fullName,
        Set<Role> roles,
        boolean enabled,
        String phone,
        boolean emailNotifications,
        boolean smsNotifications,
        boolean mustChangePassword,
        boolean totpEnabled,
        boolean locked,
        Long branchId,
        Instant lastLoginAt) {

    public static UserResponse from(User u) {
        return new UserResponse(u.getId(), u.getUsername(), u.getEmail(),
                u.getFullName(), u.getRoles(), u.isEnabled(), u.getPhone(), u.isEmailNotifications(),
                u.isSmsNotifications(),
                u.isMustChangePassword(), u.isTotpEnabled(), u.isLocked(), u.getBranchId(), u.getLastLoginAt());
    }
}
