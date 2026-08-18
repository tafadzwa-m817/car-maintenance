package zw.co.clins.dto;

import java.math.BigDecimal;

public record TechnicianProfileRequest(
        String specialization,
        String skills,
        String certifications,
        String phone,
        BigDecimal hourlyRate,
        String bio) {
}
