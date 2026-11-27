package vn.radartygia.refdata.service;

import java.time.LocalDate;
import java.util.List;
import java.util.NavigableMap;
import java.util.Set;
import vn.radartygia.pricing.domain.RateComparison.ListedRate;
import vn.radartygia.refdata.dto.HolidayRequest;
import vn.radartygia.refdata.dto.HolidayResponse;

public interface ReferenceDataService {

    /** Holidays of a calendar year (both markets), by date. */
    List<HolidayResponse> holidays(int year);

    /** Duplicate (date, market) → 409 HOLIDAY_DUPLICATE. */
    HolidayResponse createHoliday(HolidayRequest request);

    void deleteHoliday(Long id);

    /** VN and US holidays merged (for {@code BusinessCalendar}). */
    Set<LocalDate> holidayDates();

    /** Listed rates of a currency by date (for the S₀ lookup). */
    NavigableMap<LocalDate, ListedRate> listedRates(String currency);
}
