package zw.co.clins.dto;

import jakarta.validation.constraints.Email;

/** Self-service profile edits. All fields optional; null leaves a value unchanged. */
public record UpdateProfileRequest(
        String fullName,
        @Email String email,
        String phone,
        Boolean emailNotifications,
        Boolean smsNotifications) {
}
