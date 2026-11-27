package vn.radartygia.pricing.domain;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Objects;
import java.util.Set;

/**
 * Working days for FX settlement (spec 6.1): not Saturday / Sunday and not a VN or US market holiday. The holiday set
 * comes from the ngay_nghi table (both markets merged).
 */
public final class BusinessCalendar {

    /** Spot settles T+2 working days after the data date. */
    public static final int SPOT_LAG_DAYS = 2;

    private final Set<LocalDate> holidays;

    public BusinessCalendar(Set<LocalDate> holidays) {
        this.holidays = Set.copyOf(Objects.requireNonNull(holidays));
    }

    public boolean isBusinessDay(LocalDate date) {
        DayOfWeek dow = date.getDayOfWeek();
        return dow != DayOfWeek.SATURDAY && dow != DayOfWeek.SUNDAY && !holidays.contains(date);
    }

    public LocalDate addBusinessDays(LocalDate from, int days) {
        LocalDate d = from;
        int added = 0;
        while (added < days) {
            d = d.plusDays(1);
            if (isBusinessDay(d)) {
                added++;
            }
        }
        return d;
    }

    /** Ngày giao ngay = ngày dữ liệu + 2 ngày làm việc. */
    public LocalDate spotDate(LocalDate dataDate) {
        return addBusinessDays(dataDate, SPOT_LAG_DAYS);
    }

    /** d = calendar days from spot date to value date. */
    public static int days(LocalDate spotDate, LocalDate valueDate) {
        return Math.toIntExact(ChronoUnit.DAYS.between(spotDate, valueDate));
    }
}
