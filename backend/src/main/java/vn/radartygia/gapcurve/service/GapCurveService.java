package vn.radartygia.gapcurve.service;

import java.time.LocalDate;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import vn.radartygia.gapcurve.dto.CreateGapCurveRequest;
import vn.radartygia.gapcurve.dto.GapCurveDetail;
import vn.radartygia.gapcurve.dto.GapCurveSeries;
import vn.radartygia.gapcurve.dto.GapCurveSummary;
import vn.radartygia.gapcurve.dto.SpotSuggestion;
import vn.radartygia.shared.web.PageResponse;

public interface GapCurveService {

    /** Longest date range (inclusive) a series request may cover. */
    int MAX_SERIES_DAYS = 366;

    /** The effective session (latest data date, then latest id) with deltas vs. the session before it. */
    Optional<GapCurveDetail> current();

    GapCurveDetail get(Long id);

    PageResponse<GapCurveSummary> history(Pageable pageable);

    /**
     * Daily series of one tenor over [from, to] (at most {@code MAX_SERIES_DAYS} days): per data date the last session
     * of that day, with Δ vs. the previous data date (looked up before {@code from} for the first point).
     */
    GapCurveSeries series(String tenor, LocalDate from, LocalDate to);

    /**
     * Publishes a new session: validates spot and the 10 tenors, derives the non-entered side values, saves, audits.
     * Fails with 409 GAP_CURVE_STALE if {@code basedOnVersionId} is no longer the effective session, and with 400
     * when the data date is earlier than the effective session's date.
     */
    GapCurveDetail create(CreateGapCurveRequest request);

    /** USD/VND bank buy/sell from the cost price table for that date, if present. */
    Optional<SpotSuggestion> spotSuggestion(LocalDate dataDate);
}
