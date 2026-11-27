package vn.radartygia.gapcurve.dto;

import java.time.LocalDate;
import java.util.List;

/** Daily USD/VND gap series of one tenor over [from, to]; dates without a session are simply absent. */
public record GapCurveSeries(String tenor, int days, LocalDate from, LocalDate to, List<GapCurveSeriesPoint> points) {
}
