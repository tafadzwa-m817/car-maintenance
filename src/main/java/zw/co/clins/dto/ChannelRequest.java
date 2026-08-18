package zw.co.clins.dto;

import jakarta.validation.constraints.NotBlank;

public record ChannelRequest(
        @NotBlank String name,
        String description) {
}
