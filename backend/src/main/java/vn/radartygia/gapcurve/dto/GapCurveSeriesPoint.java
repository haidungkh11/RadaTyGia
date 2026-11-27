package vn.radartygia.gapcurve.dto;

import java.time.LocalDate;

/**
 * One data date of a tenor's daily series: values of the last session published that day. Decimals are plain strings.
 * Δ is versus the previous data date that has a session (null for the very first session).
 */
public record GapCurveSeriesPoint(LocalDate dataDate, Long versionId, String spotBuy, String spotSell,
        String gapBuy, String gapSell, String pointBuy, String pointSell,
        GapDeltaResponse deltaBuy, GapDeltaResponse deltaSell) {
}
