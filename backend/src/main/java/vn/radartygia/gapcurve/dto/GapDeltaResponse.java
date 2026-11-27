package vn.radartygia.gapcurve.dto;

import vn.radartygia.gapcurve.service.GapMath;

/** Δ versus the previous session: change in %/year, basis points, relative % (null if previous gap was 0). */
public record GapDeltaResponse(String change, String bp, String relativePercent, boolean alert) {

    public static GapDeltaResponse from(GapMath.Delta d) {
        return new GapDeltaResponse(d.change().toPlainString(), d.bp().stripTrailingZeros().toPlainString(),
                d.relativePercent() == null ? null : d.relativePercent().toPlainString(), d.alert());
    }
}
