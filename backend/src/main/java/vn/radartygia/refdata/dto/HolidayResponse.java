package vn.radartygia.refdata.dto;

import java.time.LocalDate;
import vn.radartygia.refdata.entity.Market;
import vn.radartygia.refdata.entity.MarketHoliday;

public record HolidayResponse(Long id, LocalDate date, Market market, String note) {

    public static HolidayResponse from(MarketHoliday h) {
        return new HolidayResponse(h.getId(), h.getHolidayDate(), h.getMarket(), h.getNote());
    }
}
