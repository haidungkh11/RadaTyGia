package vn.radartygia.pricing.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Optional;

/**
 * Comparison with the issue-date rate S₀ and NIM guidance (spec 8.1, 9.1–9.4). Never compares with today's listed
 * spot (spec principle 3). Signs: a positive benefit is good for the customer.
 */
public final class RateComparison {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);
    private static final int PCT_SCALE = 10;

    /** Default threshold nguong_dang_ke_pct = 0,2%. */
    public static final BigDecimal DEFAULT_SIGNIFICANT_PCT = new BigDecimal("0.2");
    /** Default scenario shocks (spec 9.3): −2%, −1%, 0, +1%, +2%, +3%. */
    public static final List<BigDecimal> DEFAULT_SCENARIOS = List.of(new BigDecimal("-2"), new BigDecimal("-1"),
            BigDecimal.ZERO, BigDecimal.ONE, new BigDecimal("2"), new BigDecimal("3"));

    /** Nhận định cho RM (spec 9.2). Customers never see these labels. */
    public enum Verdict {
        FAVORABLE, NEUTRAL, CONSIDER;

        public String label(Side side) {
            return switch (this) {
                case FAVORABLE -> side == Side.CUSTOMER_BUYS ? "NÊN MUA KỲ HẠN" : "NÊN BÁN KỲ HẠN";
                case NEUTRAL -> "TRUNG LẬP";
                case CONSIDER -> "CÂN NHẮC";
            };
        }
    }

    /** Spec 8.1 levels. */
    public enum NimLevel { OK, WARN, BLOCKED }

    /** Listed website rate of a day (lich_su_ty_gia): NH mua / NH bán. */
    public record ListedRate(BigDecimal bankBuy, BigDecimal bankSell) {
    }

    /** S₀ and where it came from. {@code date} is the listed-rate date used (null for a manual rate). */
    public record IssueRate(BigDecimal rate, Source source, LocalDate date) {
        public enum Source { MANUAL, LISTED }
    }

    /** NIM caps (spec 9.4); negative values mean the cost is already worse than S₀. */
    public record NimRoom(BigDecimal distance, BigDecimal maxNoWorse, BigDecimal maxKeepBenefit) {
    }

    public record Scenario(BigDecimal shockPct, BigDecimal rateAtPayment, BigDecimal unhedgedVnd,
            BigDecimal hedgedVnd, BigDecimal hedgeAdvantageVnd) {
    }

    private RateComparison() {
    }

    /**
     * S₀ (spec 9.1): the manual issue rate if given; otherwise the listed rate on the issue date, or the latest one
     * before it. Customer buys → NH bán, customer sells → NH mua. Empty → "Chưa có tỷ giá ngày phát hành".
     */
    public static Optional<IssueRate> issueRate(BigDecimal manualRate, LocalDate issueDate,
            NavigableMap<LocalDate, ListedRate> listed, Side side) {
        if (manualRate != null) {
            return Optional.of(new IssueRate(manualRate, IssueRate.Source.MANUAL, null));
        }
        if (issueDate == null || listed == null) {
            return Optional.empty();
        }
        Map.Entry<LocalDate, ListedRate> entry = listed.floorEntry(issueDate);
        if (entry == null) {
            return Optional.empty();
        }
        BigDecimal rate = side == Side.CUSTOMER_BUYS ? entry.getValue().bankSell() : entry.getValue().bankBuy();
        return Optional.of(new IssueRate(rate, IssueRate.Source.LISTED, entry.getKey()));
    }

    /** Lợi ích so với mốc M: khách mua A × (M − F); khách bán A × (F − M). */
    public static BigDecimal benefit(BigDecimal amount, BigDecimal mark, BigDecimal forward, Side side) {
        BigDecimal perUnit = side == Side.CUSTOMER_BUYS ? mark.subtract(forward) : forward.subtract(mark);
        return amount.multiply(perUnit);
    }

    /** Tỷ lệ so với S₀ in %: khách mua (S₀ − F)/S₀; khách bán (F − S₀)/S₀. Positive = better for the customer. */
    public static BigDecimal benefitPct(BigDecimal s0, BigDecimal forward, Side side) {
        BigDecimal diff = side == Side.CUSTOMER_BUYS ? s0.subtract(forward) : forward.subtract(s0);
        return diff.multiply(HUNDRED).divide(s0, PCT_SCALE, RoundingMode.HALF_UP);
    }

    /** Spec 9.2, F = giá chào (with NIM). */
    public static Verdict verdict(BigDecimal s0, BigDecimal forward, Side side, BigDecimal significantPct) {
        BigDecimal pct = benefitPct(s0, forward, side);
        if (pct.compareTo(significantPct) > 0) {
            return Verdict.FAVORABLE;
        }
        if (pct.negate().compareTo(significantPct) > 0) {
            return Verdict.CONSIDER;
        }
        return Verdict.NEUTRAL;
    }

    /**
     * Spec 9.4: distance = S₀ − F_vốn (mua) | F_vốn − S₀ (bán); NIM không xấu hơn đầu kỳ = floor(distance);
     * NIM giữ lợi x% = floor(distance − S₀ × x%).
     */
    public static NimRoom nimRoom(BigDecimal s0, BigDecimal cost, Side side, BigDecimal keepBenefitPct) {
        BigDecimal distance = side == Side.CUSTOMER_BUYS ? s0.subtract(cost) : cost.subtract(s0);
        BigDecimal keep = distance.subtract(s0.multiply(keepBenefitPct).divide(HUNDRED, PCT_SCALE, RoundingMode.HALF_UP));
        return new NimRoom(distance, distance.setScale(0, RoundingMode.FLOOR), keep.setScale(0, RoundingMode.FLOOR));
    }

    /**
     * Spec 8.1: NIM &lt; 0 → BLOCKED; outside [floor, ceiling], above the keep-benefit cap or above the no-worse cap →
     * WARN (a note is required); otherwise OK. {@code room} may be null when S₀ is unknown.
     */
    public static NimLevel nimLevel(BigDecimal nim, BigDecimal floor, BigDecimal ceiling, NimRoom room) {
        if (nim.signum() < 0) {
            return NimLevel.BLOCKED;
        }
        if (nim.compareTo(floor) < 0 || nim.compareTo(ceiling) > 0) {
            return NimLevel.WARN;
        }
        if (room != null && (nim.compareTo(room.maxKeepBenefit()) > 0 || nim.compareTo(room.maxNoWorse()) > 0)) {
            return NimLevel.WARN;
        }
        return NimLevel.OK;
    }

    /**
     * Spec 9.3: rate at payment = round_0dp(S₀ × (1 + x%)); unhedged = A × rate; hedged = A × F; advantage of hedging =
     * unhedged − hedged (khách mua) | hedged − unhedged (khách bán). Reference simulation, not a forecast.
     */
    public static List<Scenario> scenarios(BigDecimal s0, BigDecimal forward, BigDecimal amount, Side side,
            List<BigDecimal> shocksPct) {
        List<Scenario> rows = new ArrayList<>();
        BigDecimal hedged = amount.multiply(forward);
        for (BigDecimal shock : shocksPct) {
            BigDecimal rate = s0.multiply(HUNDRED.add(shock)).divide(HUNDRED, 0, RoundingMode.HALF_UP);
            BigDecimal unhedged = amount.multiply(rate);
            BigDecimal advantage = side == Side.CUSTOMER_BUYS ? unhedged.subtract(hedged) : hedged.subtract(unhedged);
            rows.add(new Scenario(shock, rate, unhedged, hedged, advantage));
        }
        return rows;
    }

    /** NIM bình quân = tổng lợi nhuận VND / tổng doanh số ngoại tệ (empty when there is no volume). */
    public static Optional<BigDecimal> averageNim(BigDecimal totalProfitVnd, BigDecimal totalVolume) {
        if (totalVolume == null || totalVolume.signum() <= 0 || totalProfitVnd == null) {
            return Optional.empty();
        }
        return Optional.of(totalProfitVnd.divide(totalVolume, 2, RoundingMode.HALF_UP));
    }
}
