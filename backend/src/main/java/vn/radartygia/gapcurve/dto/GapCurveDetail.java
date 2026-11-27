package vn.radartygia.gapcurve.dto;

import java.util.List;

/** A session with its 10 rows and, if any, the previous session the deltas compare against. */
public record GapCurveDetail(GapCurveSummary version, GapCurveSummary previous, boolean effective,
        List<GapRowResponse> rows) {
}
