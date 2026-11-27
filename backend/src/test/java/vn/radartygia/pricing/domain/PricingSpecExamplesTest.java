package vn.radartygia.pricing.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;
import vn.radartygia.pricing.domain.RateComparison.IssueRate;
import vn.radartygia.pricing.domain.RateComparison.ListedRate;
import vn.radartygia.pricing.domain.RateComparison.NimLevel;
import vn.radartygia.pricing.domain.RateComparison.NimRoom;
import vn.radartygia.pricing.domain.RateComparison.Scenario;
import vn.radartygia.pricing.domain.RateComparison.Verdict;

/**
 * Worked examples of the business specification "Điểm Tựa XNK" v1.14 (sections 6.1–6.4, 7, 9.1–9.4) — simulated
 * spec data used only as test vectors.
 */
class PricingSpecExamplesTest {

    private static final BusinessCalendar NO_HOLIDAYS = new BusinessCalendar(Set.of());
    private static final LocalDate DATA_DATE = LocalDate.of(2026, 11, 19); // Thứ 5

    private static BigDecimal d(String v) {
        return new BigDecimal(v);
    }

    /** Only the tenors relevant to the examples; buy side mirrors sell where unused. */
    private static final List<CurvePoint> CURVE = List.of(
            new CurvePoint(1, d("1.5"), d("1.6")),
            new CurvePoint(21, d("1.7"), d("2.1406")),
            new CurvePoint(30, d("1.75"), d("2.1927")),
            new CurvePoint(365, d("2.5"), d("2.9")));

    // ------------------------------------------------------------------ 6.1 spot date and days

    @Test
    void spotDateIsTwoWorkingDaysAfterDataDate() {
        LocalDate spot = NO_HOLIDAYS.spotDate(DATA_DATE);
        assertThat(spot).isEqualTo(LocalDate.of(2026, 11, 23)); // Thứ 2
        assertThat(BusinessCalendar.days(spot, LocalDate.of(2026, 12, 15))).isEqualTo(22);
        assertThat(BusinessCalendar.days(spot, LocalDate.of(2027, 1, 4))).isEqualTo(42);
    }

    @Test
    void holidaysOfEitherMarketPushTheSpotDate() {
        BusinessCalendar calendar = new BusinessCalendar(Set.of(LocalDate.of(2026, 11, 26))); // e.g. US Thanksgiving
        assertThat(calendar.spotDate(LocalDate.of(2026, 11, 24))).isEqualTo(LocalDate.of(2026, 11, 27));
    }

    // ------------------------------------------------------------------ 6.2 interpolation

    @Test
    void interpolatesLinearlyBetweenNeighbouringTenors() {
        ForwardPricing.InterpolatedGap gap = ForwardPricing.interpolate(CURVE, 22, Side.CUSTOMER_BUYS);
        assertThat(gap.lowerDays()).isEqualTo(21);
        assertThat(gap.upperDays()).isEqualTo(30);
        assertThat(gap.gapPct().setScale(5, RoundingMode.HALF_UP)).isEqualByComparingTo("2.14639");
    }

    @Test
    void shortDatesUseFirstTenorAndLongDatesGoToTreasury() {
        assertThat(ForwardPricing.interpolate(CURVE, 1, Side.CUSTOMER_SELLS).gapPct()).isEqualByComparingTo("1.5");
        assertThat(ForwardPricing.interpolate(CURVE, 30, Side.CUSTOMER_BUYS).gapPct()).isEqualByComparingTo("2.1927");
        assertThatThrownBy(() -> ForwardPricing.interpolate(CURVE, 366, Side.CUSTOMER_BUYS))
                .isInstanceOf(PricingException.class)
                .extracting(e -> ((PricingException) e).code()).isEqualTo(PricingException.OUT_OF_CURVE);
    }

    // ------------------------------------------------------------------ 6.3 / 6.4 cost and quote

    @Test
    void il260412CustomerBuysExample() {
        ForwardPricing.ForwardCost cost = ForwardPricing.cost(NO_HOLIDAYS, DATA_DATE, LocalDate.of(2026, 12, 15),
                d("25745"), d("25755"), CURVE, Side.CUSTOMER_BUYS);
        assertThat(cost.days()).isEqualTo(22);
        assertThat(cost.spot()).isEqualByComparingTo("25755");
        assertThat(cost.points().setScale(1, RoundingMode.HALF_UP)).isEqualByComparingTo("33.3");
        assertThat(cost.cost()).isEqualByComparingTo("25788");

        BigDecimal quote = ForwardPricing.quote(cost.cost(), d("25"), Side.CUSTOMER_BUYS);
        assertThat(quote).isEqualByComparingTo("25813");
        assertThat(ForwardPricing.nimPctOfValue(d("25"), quote).setScale(3, RoundingMode.HALF_UP))
                .isEqualByComparingTo("0.097");
        assertThat(ForwardPricing.totalVsSpotPct(quote, cost.spot()).setScale(3, RoundingMode.HALF_UP))
                .isEqualByComparingTo("0.225");
    }

    @Test
    void elc260091aCustomerSellsExample() {
        BigDecimal points = ForwardPricing.points(d("25745"), d("1.78004"), 42);
        assertThat(points.setScale(1, RoundingMode.HALF_UP)).isEqualByComparingTo("52.7");
        BigDecimal cost = d("25745").add(points).setScale(0, RoundingMode.HALF_UP);
        assertThat(cost).isEqualByComparingTo("25798");
        BigDecimal quote = ForwardPricing.quote(cost, d("25"), Side.CUSTOMER_SELLS);
        assertThat(quote).isEqualByComparingTo("25773");
        assertThat(ForwardPricing.totalVsSpotPct(quote, d("25745")).setScale(3, RoundingMode.HALF_UP))
                .isEqualByComparingTo("0.109");
    }

    @Test
    void customerSellsUsesBuySpotAndBuyCurve() {
        ForwardPricing.ForwardCost cost = ForwardPricing.cost(NO_HOLIDAYS, DATA_DATE, LocalDate.of(2026, 12, 23),
                d("25745"), d("25755"), CURVE, Side.CUSTOMER_SELLS);
        assertThat(cost.spot()).isEqualByComparingTo("25745");
        assertThat(cost.gap().gapPct()).isEqualByComparingTo("1.75"); // d = 30 → 1M buy
    }

    @Test
    void valueDateMustBeAfterSpotDateAndNimNotNegative() {
        assertThatThrownBy(() -> ForwardPricing.cost(NO_HOLIDAYS, DATA_DATE, LocalDate.of(2026, 11, 23),
                d("25745"), d("25755"), CURVE, Side.CUSTOMER_BUYS))
                .isInstanceOf(PricingException.class)
                .extracting(e -> ((PricingException) e).code()).isEqualTo(PricingException.VALUE_DATE_NOT_AFTER_SPOT);
        assertThatThrownBy(() -> ForwardPricing.quote(d("25788"), d("-1"), Side.CUSTOMER_BUYS))
                .isInstanceOf(PricingException.class);
    }

    // ------------------------------------------------------------------ 7 obligation and proposal

    @Test
    void upasObligationAndPolicyShortfall() {
        BigDecimal obligation = HedgePolicy.upasObligation(d("1000000"), d("4.2"), 210);
        assertThat(obligation).isEqualByComparingTo("1024500");

        HedgePolicy.HedgeState state = HedgePolicy.state(obligation, d("204900"), 26, HedgePolicy.Ratios.DEFAULT);
        assertThat(state.policyPct()).isEqualByComparingTo("90");
        assertThat(state.open()).isEqualByComparingTo("819600");
        assertThat(state.shortfall()).isEqualByComparingTo("717150");
        assertThat(state.proposed()).isEqualByComparingTo("717150");
    }

    @Test
    void policyBandsAndProposalWhenPolicyIsMet() {
        HedgePolicy.Ratios r = HedgePolicy.Ratios.DEFAULT;
        assertThat(HedgePolicy.policyPct(30, r)).isEqualByComparingTo("90");
        assertThat(HedgePolicy.policyPct(31, r)).isEqualByComparingTo("60");
        assertThat(HedgePolicy.policyPct(90, r)).isEqualByComparingTo("60");
        assertThat(HedgePolicy.policyPct(180, r)).isEqualByComparingTo("30");
        assertThat(HedgePolicy.policyPct(181, r)).isEqualByComparingTo("0");

        // 30% required at 120 days, already 50% hedged → no shortfall, propose the open amount.
        HedgePolicy.HedgeState met = HedgePolicy.state(d("100000"), d("50000"), 120, r);
        assertThat(met.shortfall()).isEqualByComparingTo("0");
        assertThat(met.proposed()).isEqualByComparingTo("50000");
        // Over-hedged never gives a negative open amount.
        assertThat(HedgePolicy.state(d("100"), d("150"), 10, r).open()).isEqualByComparingTo("0");
        assertThat(HedgePolicy.forecastObligation(d("300000"), d("70"))).isEqualByComparingTo("210000");
    }

    // ------------------------------------------------------------------ 9 comparison with S₀

    @Test
    void issueRateUsesManualThenListedOnOrBeforeIssueDate() {
        TreeMap<LocalDate, ListedRate> listed = new TreeMap<>();
        listed.put(LocalDate.of(2026, 9, 29), new ListedRate(d("26004"), d("26154")));
        listed.put(LocalDate.of(2026, 10, 1), new ListedRate(d("25802"), d("25952")));

        IssueRate buy = RateComparison.issueRate(null, LocalDate.of(2026, 9, 29), listed, Side.CUSTOMER_BUYS)
                .orElseThrow();
        assertThat(buy.rate()).isEqualByComparingTo("26154");
        assertThat(buy.source()).isEqualTo(IssueRate.Source.LISTED);

        IssueRate sell = RateComparison.issueRate(null, LocalDate.of(2026, 10, 3), listed, Side.CUSTOMER_SELLS)
                .orElseThrow();
        assertThat(sell.rate()).isEqualByComparingTo("25802");
        assertThat(sell.date()).isEqualTo(LocalDate.of(2026, 10, 1));

        assertThat(RateComparison.issueRate(d("26100"), LocalDate.of(2026, 9, 29), listed, Side.CUSTOMER_BUYS)
                .orElseThrow().source()).isEqualTo(IssueRate.Source.MANUAL);
        assertThat(RateComparison.issueRate(null, LocalDate.of(2026, 9, 1), listed, Side.CUSTOMER_BUYS)).isEmpty();
    }

    @Test
    void il260412BenefitVerdictAndNimRoom() {
        BigDecimal s0 = d("26154");
        BigDecimal quote = d("25813");
        assertThat(RateComparison.benefit(d("717150"), s0, quote, Side.CUSTOMER_BUYS))
                .isEqualByComparingTo("244548150");
        assertThat(RateComparison.benefitPct(s0, quote, Side.CUSTOMER_BUYS).setScale(2, RoundingMode.HALF_UP))
                .isEqualByComparingTo("1.30");
        assertThat(RateComparison.verdict(s0, quote, Side.CUSTOMER_BUYS, RateComparison.DEFAULT_SIGNIFICANT_PCT))
                .isEqualTo(Verdict.FAVORABLE);

        NimRoom room = RateComparison.nimRoom(s0, d("25788"), Side.CUSTOMER_BUYS, d("0.5"));
        assertThat(room.maxNoWorse()).isEqualByComparingTo("366");
        assertThat(room.maxKeepBenefit()).isEqualByComparingTo("235");

        assertThat(RateComparison.nimLevel(d("25"), d("10"), d("40"), room)).isEqualTo(NimLevel.OK);
        assertThat(RateComparison.nimLevel(d("45"), d("10"), d("40"), room)).isEqualTo(NimLevel.WARN);
        assertThat(RateComparison.nimLevel(d("5"), d("10"), d("40"), room)).isEqualTo(NimLevel.WARN);
        assertThat(RateComparison.nimLevel(d("-1"), d("10"), d("40"), room)).isEqualTo(NimLevel.BLOCKED);
    }

    @Test
    void elcCostAlreadyWorseThanIssueRateMakesEveryNimAWarning() {
        // ELC-26-0091A: S₀ (NH mua) 25.802, giá vốn 25.798 → customer sells below S₀.
        NimRoom room = RateComparison.nimRoom(d("25802"), d("25798"), Side.CUSTOMER_SELLS, d("0.5"));
        assertThat(room.maxNoWorse().signum()).isNegative();
        assertThat(RateComparison.nimLevel(d("25"), d("10"), d("40"), room)).isEqualTo(NimLevel.WARN);
        assertThat(RateComparison.verdict(d("25802"), d("25773"), Side.CUSTOMER_SELLS,
                RateComparison.DEFAULT_SIGNIFICANT_PCT)).isEqualTo(Verdict.NEUTRAL);
    }

    @Test
    void verdictThresholdsForBothSides() {
        BigDecimal t = RateComparison.DEFAULT_SIGNIFICANT_PCT;
        assertThat(RateComparison.verdict(d("10000"), d("10030"), Side.CUSTOMER_BUYS, t)).isEqualTo(Verdict.CONSIDER);
        assertThat(RateComparison.verdict(d("10000"), d("10020"), Side.CUSTOMER_BUYS, t)).isEqualTo(Verdict.NEUTRAL);
        assertThat(RateComparison.verdict(d("10000"), d("10030"), Side.CUSTOMER_SELLS, t)).isEqualTo(Verdict.FAVORABLE);
        assertThat(RateComparison.verdict(d("10000"), d("9970"), Side.CUSTOMER_SELLS, t)).isEqualTo(Verdict.CONSIDER);
    }

    @Test
    void scenarioTableMatchesSection93() {
        List<Scenario> rows = RateComparison.scenarios(d("26154"), d("25813"), d("717150"), Side.CUSTOMER_BUYS,
                RateComparison.DEFAULT_SCENARIOS);
        assertThat(rows).hasSize(6);
        assertThat(rows.get(0).rateAtPayment()).isEqualByComparingTo("25631");
        assertThat(rows.get(0).unhedgedVnd()).isEqualByComparingTo("18381271650");
        assertThat(rows.get(0).hedgedVnd()).isEqualByComparingTo("18511792950");
        assertThat(rows.get(0).hedgeAdvantageVnd()).isEqualByComparingTo("-130521300");
        assertThat(rows.get(1).rateAtPayment()).isEqualByComparingTo("25892");
        assertThat(rows.get(1).hedgeAdvantageVnd()).isEqualByComparingTo("56654850");
        assertThat(rows.get(2).hedgeAdvantageVnd()).isEqualByComparingTo("244548150");
        assertThat(rows.get(3).rateAtPayment()).isEqualByComparingTo("26416");
        assertThat(rows.get(4).hedgeAdvantageVnd()).isEqualByComparingTo("619617600");
        assertThat(rows.get(5).rateAtPayment()).isEqualByComparingTo("26939");
        assertThat(rows.get(5).hedgeAdvantageVnd()).isEqualByComparingTo("807510900");
    }

    @Test
    void averageNim() {
        assertThat(RateComparison.averageNim(d("39000000"), d("1000000")).orElseThrow()).isEqualByComparingTo("39");
        assertThat(RateComparison.averageNim(d("1"), BigDecimal.ZERO)).isEmpty();
    }
}
