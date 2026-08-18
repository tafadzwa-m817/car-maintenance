package zw.co.clins.dto;

import jakarta.validation.constraints.NotBlank;

import java.util.Set;

public record WorkGroupRequest(
        @NotBlank String name,
        String description,
        Long leaderUserId,
        Set<Long> memberUserIds) {
}
