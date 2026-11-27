package vn.radartygia.gapcurve;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import vn.radartygia.gapcurve.service.GapMath;

/** Same vectors as frontend shared/decimal-math.spec.ts — both implementations must agree. */
class GapMathTest {

    private static BigDecimal d(String v) {
        return new BigDecimal(v);
    }

    @Test
    void pointsFromGapRoundsHalfUpToWholeVnd() {
        assertThat(GapMath.pointsFromGap(d("25733"), d("2.25"), 365).toPlainString()).isEqualTo("579");
        assertThat(GapMath.pointsFromGap(d("25733"), d("1.7"), 7).toPlainString()).isEqualTo("8");
        assertThat(GapMath.pointsFromGap(d("25733"), d("1.9211"), 91).toPlainString()).isEqualTo("123");
        assertThat(GapMath.pointsFromGap(d("25740"), d("2.27"), 61).toPlainString()).isEqualTo("98");
        assertThat(GapMath.pointsFromGap(d("25740"), d("2.7"), 365).toPlainString()).isEqualTo("695");
        assertThat(GapMath.pointsFromGap(d("25733"), d("-1.6"), 1).toPlainString()).isEqualTo("-1");
    }

    @Test
    void gapFromPointsRoundsHalfUpToFourDecimals() {
        assertThat(GapMath.gapFromPoints(d("25733"), d("26"), 21).toPlainString()).isEqualTo("1.7561");
        assertThat(GapMath.gapFromPoints(d("25733"), d("579"), 365).toPlainString()).isEqualTo("2.2500");
        assertThat(GapMath.gapFromPoints(d("25740"), d("695"), 365).toPlainString()).isEqualTo("2.7001");
    }

    @Test
    void deltaMetricsAndAlertThreshold() {
        GapMath.Delta same = GapMath.delta(d("1.6000"), d("1.6000"));
        assertThat(same.unchanged()).isTrue();
        assertThat(same.alert()).isFalse();

        GapMath.Delta up = GapMath.delta(d("1.6500"), d("1.6000"));
        assertThat(up.change().toPlainString()).isEqualTo("0.0500");
        assertThat(up.bp().stripTrailingZeros().toPlainString()).isEqualTo("5");
        assertThat(up.relativePercent().toPlainString()).isEqualTo("3.1");
        assertThat(up.alert()).isFalse();

        GapMath.Delta down = GapMath.delta(d("1.3000"), d("1.6000"));
        assertThat(down.bp().stripTrailingZeros().toPlainString()).isEqualTo("-30");
        assertThat(down.relativePercent().toPlainString()).isEqualTo("-18.8");
        assertThat(down.alert()).isTrue();

        assertThat(GapMath.delta(d("0.5000"), d("0.0000")).relativePercent()).isNull();
    }
}
