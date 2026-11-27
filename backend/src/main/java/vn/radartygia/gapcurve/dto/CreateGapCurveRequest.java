package vn.radartygia.gapcurve.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;

/**
 * Publishes a new session of the curve. {@code basedOnVersionId} is the effective version the draft was compared
 * against (null if none); if another session was published meanwhile the request fails with 409 GAP_CURVE_STALE.
 */
public record CreateGapCurveRequest(
        @NotNull LocalDate dataDate,
        @NotBlank @Pattern(regexp = SPOT, message = SPOT_MESSAGE) String spotBuy,
        @NotBlank @Pattern(regexp = SPOT, message = SPOT_MESSAGE) String spotSell,
        @NotNull @Size(min = 10, max = 10, message = "Phải có đủ 10 kỳ hạn") List<@Valid @NotNull GapRowInput> rows,
        Long basedOnVersionId) {

    public static final String SPOT = "^\\d{1,13}(\\.\\d{1,6})?$";
    static final String SPOT_MESSAGE = "Spot: số dương, tối đa 6 chữ số thập phân";
}
