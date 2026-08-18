package zw.co.clins.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.util.List;

/**
 * Records a goods-received note against a purchase order. Each entry receives a
 * quantity for one line; partial receipts are allowed and may be repeated until
 * the line is fully received.
 */
public record ReceiveGoodsRequest(
        @NotEmpty @Valid List<Line> lines,
        String reference) {

    public record Line(
            @NotNull Long lineId,
            @NotNull @Positive Integer quantity) {
    }
}
