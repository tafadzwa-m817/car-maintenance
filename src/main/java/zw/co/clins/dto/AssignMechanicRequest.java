package zw.co.clins.dto;

import jakarta.validation.constraints.NotNull;

public record AssignMechanicRequest(
        @NotNull Long mechanicId) {
}
