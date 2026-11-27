package vn.radartygia.gapcurve.dto;

import vn.radartygia.gapcurve.entity.Basis;

/** A saved tenor row; deltas are null when there is no previous session. */
public record GapRowResponse(String tenor, int days, String gapBuy, String gapSell, String pointBuy,
        String pointSell, Basis buyBasis, Basis sellBasis, GapDeltaResponse deltaBuy, GapDeltaResponse deltaSell) {
}
