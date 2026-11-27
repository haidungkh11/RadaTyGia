package vn.radartygia.gapcurve.service;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Gap ↔ points conversion and change metrics, exact decimal arithmetic only.
 * <ul>
 *   <li>points = spot × gap / 100 × days / 365, rounded HALF_UP to whole VND</li>
 *   <li>gap = points × 365 × 100 / (spot × days), rounded HALF_UP to 4 decimals (%/year)</li>
 *   <li>Δ (%/year) = new − old; bp = Δ × 100; relative % = Δ / old × 100 (1 decimal, null when old = 0)</li>
 * </ul>
 * The Angular client implements the same rules with BigInt (shared/decimal-math.ts); keep them in sync.
 */
public final class GapMath {

    public static final int GAP_SCALE = 4;
    public static final int POINT_SCALE = 0;
    /** |Δ| at or above this many basis points is highlighted. */
    public static final BigDecimal ALERT_BP = new BigDecimal("30");

    private static final BigDecimal DAYS_PER_YEAR = new BigDecimal("365");
    private static final BigDecimal HUNDRED = new BigDecimal("100");

    private GapMath() {
    }

    public static BigDecimal pointsFromGap(BigDecimal spot, BigDecimal gapPercent, int days) {
        return spot.multiply(gapPercent).multiply(BigDecimal.valueOf(days))
                .divide(HUNDRED.multiply(DAYS_PER_YEAR), POINT_SCALE, RoundingMode.HALF_UP);
    }

    public static BigDecimal gapFromPoints(BigDecimal spot, BigDecimal points, int days) {
        return points.multiply(DAYS_PER_YEAR).multiply(HUNDRED)
                .divide(spot.multiply(BigDecimal.valueOf(days)), GAP_SCALE, RoundingMode.HALF_UP);
    }

    /** Change metrics of a gap versus its previous value. */
    public record Delta(BigDecimal change, BigDecimal bp, BigDecimal relativePercent, boolean alert) {

        public boolean unchanged() {
            return change.signum() == 0;
        }
    }

    public static Delta delta(BigDecimal current, BigDecimal previous) {
        BigDecimal change = current.subtract(previous).setScale(GAP_SCALE, RoundingMode.UNNECESSARY);
        BigDecimal bp = change.multiply(HUNDRED).setScale(2, RoundingMode.UNNECESSARY);
        BigDecimal relative = previous.signum() == 0 ? null
                : change.multiply(HUNDRED).divide(previous.abs(), 1, RoundingMode.HALF_UP);
        return new Delta(change, bp, relative, bp.abs().compareTo(ALERT_BP) >= 0);
    }
}
