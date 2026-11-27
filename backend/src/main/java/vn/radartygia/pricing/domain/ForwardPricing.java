package vn.radartygia.pricing.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * Forward cost and quote (spec 6.1–6.4).
 * <pre>
 *   gap(d)   = linear interpolation between neighbouring tenors (d ≤ first tenor → first tenor; d &gt; last → error)
 *   điểm     = spot × gap(d)/100 × d/365                         (kept unrounded, shown to 1 dp)
 *   giá vốn  = round_HALF_UP_0dp(spot + điểm)
 *   giá chào = giá vốn + NIM (khách mua) | giá vốn − NIM (khách bán)
 * </pre>
 * Intermediate divisions use {@link #SCALE} decimals (HALF_UP); only the cost is rounded by business rule.
 */
public final class ForwardPricing {

    /** Scale of intermediate results (interpolated gap, points). */
    public static final int SCALE = 10;
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);
    private static final BigDecimal DAYS_IN_YEAR = BigDecimal.valueOf(365);

    private ForwardPricing() {
    }

    /** Interpolated gap (%/năm) plus the tenors used, for the "Cách tính giá" panel. */
    public record InterpolatedGap(BigDecimal gapPct, int lowerDays, int upperDays) {
    }

    /** Everything the pricing desk shows about the cost leg. */
    public record ForwardCost(LocalDate spotDate, int days, BigDecimal spot, InterpolatedGap gap, BigDecimal points,
            BigDecimal cost) {
    }

    public static InterpolatedGap interpolate(List<CurvePoint> curve, int days, Side side) {
        if (curve == null || curve.isEmpty()) {
            throw new PricingException(PricingException.INVALID_INPUT, "Chưa có đường cong gap đang hiệu lực.");
        }
        if (days <= 0) {
            throw new PricingException(PricingException.VALUE_DATE_NOT_AFTER_SPOT,
                    "Ngày giá trị phải sau ngày giao ngay.");
        }
        List<CurvePoint> sorted = curve.stream().sorted(Comparator.comparingInt(CurvePoint::days)).toList();
        CurvePoint first = sorted.get(0);
        CurvePoint last = sorted.get(sorted.size() - 1);
        if (days > last.days()) {
            throw new PricingException(PricingException.OUT_OF_CURVE,
                    "Ngoài đường cong (quá " + last.days() + " ngày): chuyển Treasury báo giá.");
        }
        if (days <= first.days()) {
            return new InterpolatedGap(first.gapFor(side), first.days(), first.days());
        }
        for (int i = 1; i < sorted.size(); i++) {
            CurvePoint upper = sorted.get(i);
            if (days <= upper.days()) {
                CurvePoint lower = sorted.get(i - 1);
                if (days == upper.days()) {
                    return new InterpolatedGap(upper.gapFor(side), upper.days(), upper.days());
                }
                BigDecimal g0 = lower.gapFor(side);
                BigDecimal g1 = upper.gapFor(side);
                BigDecimal fraction = BigDecimal.valueOf(days - lower.days())
                        .divide(BigDecimal.valueOf(upper.days() - lower.days()), SCALE, RoundingMode.HALF_UP);
                BigDecimal gap = g0.add(g1.subtract(g0).multiply(fraction)).setScale(SCALE, RoundingMode.HALF_UP);
                return new InterpolatedGap(gap, lower.days(), upper.days());
            }
        }
        throw new IllegalStateException("unreachable");
    }

    /** Điểm kỳ hạn = spot × gap/100 × d/365 (unrounded, {@link #SCALE} decimals). */
    public static BigDecimal points(BigDecimal spot, BigDecimal gapPct, int days) {
        return spot.multiply(gapPct).multiply(BigDecimal.valueOf(days))
                .divide(HUNDRED.multiply(DAYS_IN_YEAR), SCALE, RoundingMode.HALF_UP);
    }

    /**
     * Giá vốn TSC for a value date.
     *
     * @param spotBuy  spot NH mua of the effective price set
     * @param spotSell spot NH bán of the effective price set
     */
    public static ForwardCost cost(BusinessCalendar calendar, LocalDate dataDate, LocalDate valueDate,
            BigDecimal spotBuy, BigDecimal spotSell, List<CurvePoint> curve, Side side) {
        Objects.requireNonNull(valueDate, "valueDate");
        LocalDate spotDate = calendar.spotDate(dataDate);
        if (!valueDate.isAfter(spotDate)) {
            throw new PricingException(PricingException.VALUE_DATE_NOT_AFTER_SPOT,
                    "Ngày giá trị phải sau ngày giao ngay " + spotDate + ".");
        }
        int days = BusinessCalendar.days(spotDate, valueDate);
        BigDecimal spot = side == Side.CUSTOMER_BUYS ? spotSell : spotBuy;
        InterpolatedGap gap = interpolate(curve, days, side);
        BigDecimal points = points(spot, gap.gapPct(), days);
        BigDecimal cost = spot.add(points).setScale(0, RoundingMode.HALF_UP);
        return new ForwardCost(spotDate, days, spot, gap, points, cost);
    }

    /** Giá chào = giá vốn ± NIM. NIM must not be negative (spec 8.1: blocked). */
    public static BigDecimal quote(BigDecimal cost, BigDecimal nim, Side side) {
        if (nim.signum() < 0) {
            throw new PricingException(PricingException.INVALID_INPUT, "NIM không được âm.");
        }
        return side == Side.CUSTOMER_BUYS ? cost.add(nim) : cost.subtract(nim);
    }

    /** NIM as a one-time percentage of the quoted value (spec 6.3; never annualised). */
    public static BigDecimal nimPctOfValue(BigDecimal nim, BigDecimal quote) {
        return nim.multiply(HUNDRED).divide(quote, SCALE, RoundingMode.HALF_UP);
    }

    /** |giá chào − spot| / spot in %, the total difference vs spot over the d days (spec 6.3). */
    public static BigDecimal totalVsSpotPct(BigDecimal quote, BigDecimal spot) {
        return quote.subtract(spot).abs().multiply(HUNDRED).divide(spot, SCALE, RoundingMode.HALF_UP);
    }
}
