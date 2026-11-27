package vn.radartygia.gapcurve.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import vn.radartygia.gapcurve.entity.Basis;

/**
 * One tenor row as entered. For each side the value named by the basis is required; the other is ignored on save
 * and recomputed from spot. Decimals are strings with "." (gap ≤ 4 decimals in %/year, points in whole VND).
 */
public record GapRowInput(
        @NotBlank String tenor,
        @Pattern(regexp = GAP, message = GAP_MESSAGE) String gapBuy,
        @Pattern(regexp = GAP, message = GAP_MESSAGE) String gapSell,
        @Pattern(regexp = POINT, message = POINT_MESSAGE) String pointBuy,
        @Pattern(regexp = POINT, message = POINT_MESSAGE) String pointSell,
        @NotNull Basis buyBasis,
        @NotNull Basis sellBasis) {

    public static final String GAP = "^-?\\d{1,3}(\\.\\d{1,4})?$";
    public static final String POINT = "^-?\\d{1,12}$";
    static final String GAP_MESSAGE = "Gap %/năm: tối đa 4 chữ số thập phân";
    static final String POINT_MESSAGE = "Điểm: số nguyên VND";
}
