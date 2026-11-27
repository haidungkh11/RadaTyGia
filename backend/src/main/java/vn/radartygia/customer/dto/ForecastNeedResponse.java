package vn.radartygia.customer.dto;

import java.time.LocalDate;
import vn.radartygia.customer.entity.Direction;
import vn.radartygia.customer.entity.ForecastNeed;

public record ForecastNeedResponse(Long id, String code, Direction direction, String currency,
        String amountPerPeriod, int paymentDay, LocalDate startMonth, int periods, int frequencyMonths,
        String certaintyPct, String description, LocalDate declaredDate) {

    public static ForecastNeedResponse from(ForecastNeed f) {
        return new ForecastNeedResponse(f.getId(), f.getCode(), f.getDirection(), f.getCurrency(),
                Decimals.plain(f.getAmountPerPeriod()), f.getPaymentDay(), f.getStartMonth(), f.getPeriods(),
                f.getFrequencyMonths(), Decimals.plain(f.getCertaintyPct()), f.getDescription(), f.getDeclaredDate());
    }
}
