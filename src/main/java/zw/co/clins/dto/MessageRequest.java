package zw.co.clins.dto;

import jakarta.validation.constraints.NotBlank;

public record MessageRequest(
        @NotBlank String content) {
}
