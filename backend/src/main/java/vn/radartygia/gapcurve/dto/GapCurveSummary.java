package vn.radartygia.gapcurve.dto;

import java.time.Instant;
import java.time.LocalDate;
import vn.radartygia.gapcurve.entity.GapCurveVersion;

public record GapCurveSummary(Long id, String baseCurrency, String quoteCurrency, LocalDate dataDate,
        String spotBuy, String spotSell, Instant createdTime, String createdBy) {

    public static GapCurveSummary from(GapCurveVersion v) {
        return new GapCurveSummary(v.getId(), v.getBaseCurrency(), v.getQuoteCurrency(), v.getDataDate(),
                v.getSpotBuy().toPlainString(), v.getSpotSell().toPlainString(), v.getCreatedTime(), v.getCreatedBy());
    }
}
