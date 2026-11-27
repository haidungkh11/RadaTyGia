package vn.radartygia.pricing.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * Obligation, open amount and policy shortfall (spec 7).
 * <pre>
 *   nghĩa vụ A   = số tiền chứng từ; UPAS: số tiền × (1 + lãi% × ngày tài trợ / 360); dự kiến: phần còn lại × chắc chắn%
 *   còn mở       = max(A − h, 0)
 *   tỷ lệ        = 90% nếu ≤ 30 ngày, 60% nếu ≤ 90, 30% nếu ≤ 180, 0% nếu xa hơn (chinh_sach / cs_pct_* override)
 *   phần thiếu   = max(round_HALF_UP_0dp(A × tỷ lệ) − h, 0)
 *   đề xuất      = phần thiếu nếu &gt; 0, ngược lại phần còn mở
 * </pre>
 * Currency amounts keep 2 decimals (cents) except the rounded policy target.
 */
public final class HedgePolicy {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);
    private static final int AMOUNT_SCALE = 2;

    /** Hedge ratios (%) by remaining days; defaults are cs_pct_30 / 90 / 180 = 90 / 60 / 30. */
    public record Ratios(BigDecimal pct30, BigDecimal pct90, BigDecimal pct180) {

        public static final Ratios DEFAULT = new Ratios(BigDecimal.valueOf(90), BigDecimal.valueOf(60),
                BigDecimal.valueOf(30));

        public Ratios {
            Objects.requireNonNull(pct30);
            Objects.requireNonNull(pct90);
            Objects.requireNonNull(pct180);
        }
    }

    public record HedgeState(BigDecimal obligation, BigDecimal hedged, BigDecimal open, long daysLeft,
            BigDecimal policyPct, BigDecimal shortfall, BigDecimal proposed) {
    }

    private HedgePolicy() {
    }

    /** UPAS obligation: amount × (1 + rate%/100 × financedDays / 360). */
    public static BigDecimal upasObligation(BigDecimal amount, BigDecimal ratePct, int financedDays) {
        BigDecimal factor = BigDecimal.ONE.add(ratePct.multiply(BigDecimal.valueOf(financedDays))
                .divide(HUNDRED.multiply(BigDecimal.valueOf(360)), 12, RoundingMode.HALF_UP));
        return amount.multiply(factor).setScale(AMOUNT_SCALE, RoundingMode.HALF_UP);
    }

    /** Forecast obligation: remaining × certainty%. */
    public static BigDecimal forecastObligation(BigDecimal remaining, BigDecimal certaintyPct) {
        return remaining.multiply(certaintyPct).divide(HUNDRED, AMOUNT_SCALE, RoundingMode.HALF_UP);
    }

    public static BigDecimal policyPct(long daysLeft, Ratios ratios) {
        if (daysLeft <= 30) {
            return ratios.pct30();
        }
        if (daysLeft <= 90) {
            return ratios.pct90();
        }
        if (daysLeft <= 180) {
            return ratios.pct180();
        }
        return BigDecimal.ZERO;
    }

    public static HedgeState state(BigDecimal obligation, BigDecimal hedged, long daysLeft, Ratios ratios) {
        BigDecimal open = obligation.subtract(hedged).max(BigDecimal.ZERO);
        BigDecimal pct = policyPct(daysLeft, ratios);
        BigDecimal target = obligation.multiply(pct).divide(HUNDRED, 0, RoundingMode.HALF_UP);
        BigDecimal shortfall = target.subtract(hedged).max(BigDecimal.ZERO);
        BigDecimal proposed = shortfall.signum() > 0 ? shortfall : open;
        return new HedgeState(obligation, hedged, open, daysLeft, pct, shortfall, proposed);
    }
}
