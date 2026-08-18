package zw.co.clins.dto;

import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Generates an invoice from a completed work order's labour + parts. */
public record GenerateInvoiceRequest(
        @NotNull Long workOrderId,
        BigDecimal taxRate,
        LocalDate dueDate,
        String currency) {
}
