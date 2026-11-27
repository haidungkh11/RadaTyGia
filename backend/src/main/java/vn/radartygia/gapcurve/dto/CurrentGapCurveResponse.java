package vn.radartygia.gapcurve.dto;

/** Wrapper so "no curve yet" is an explicit {@code current: null} instead of an empty body. */
public record CurrentGapCurveResponse(GapCurveDetail current) {
}
