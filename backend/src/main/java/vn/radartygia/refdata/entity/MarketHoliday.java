package vn.radartygia.refdata.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDate;

/** ngay_nghi: a market holiday; unique per (date, market). */
@Entity
@Table(name = "market_holiday")
public class MarketHoliday {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "holiday_date", nullable = false)
    private LocalDate holidayDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 2)
    private Market market;

    @Column(length = 200)
    private String note;

    protected MarketHoliday() {
        // for JPA
    }

    public MarketHoliday(LocalDate holidayDate, Market market, String note) {
        this.holidayDate = holidayDate;
        this.market = market;
        this.note = note;
    }

    public Long getId() {
        return id;
    }

    public LocalDate getHolidayDate() {
        return holidayDate;
    }

    public Market getMarket() {
        return market;
    }

    public String getNote() {
        return note;
    }
}
