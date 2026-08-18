package zw.co.clins.dto;

import zw.co.clins.entity.TechnicianProfile;
import zw.co.clins.entity.User;

import java.math.BigDecimal;

/** A technician: their user identity plus profile details (which may be empty). */
public record TechnicianResponse(
        Long userId,
        String username,
        String fullName,
        String email,
        boolean enabled,
        String specialization,
        String skills,
        String certifications,
        String phone,
        BigDecimal hourlyRate,
        String bio) {

    public static TechnicianResponse of(User u, TechnicianProfile p) {
        return new TechnicianResponse(
                u.getId(), u.getUsername(), u.getFullName(), u.getEmail(), u.isEnabled(),
                p != null ? p.getSpecialization() : null,
                p != null ? p.getSkills() : null,
                p != null ? p.getCertifications() : null,
                p != null ? p.getPhone() : null,
                p != null ? p.getHourlyRate() : null,
                p != null ? p.getBio() : null);
    }
}
