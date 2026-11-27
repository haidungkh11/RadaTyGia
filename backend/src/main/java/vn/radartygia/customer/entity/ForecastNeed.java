package vn.radartygia.customer.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;

/** nhu_cau_du_kien (loaded by Excel import only; the table is replaced as a whole). */
@Entity
@Table(name = "forecast_need")
public class ForecastNeed {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 40)
    private String code;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "customer_id", nullable = false)
    private Customer customer;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Direction direction;

    @Column(nullable = false, length = 3)
    private String currency;

    @Column(name = "amount_per_period", nullable = false, precision = 19, scale = 2)
    private BigDecimal amountPerPeriod;

    @Column(name = "payment_day", nullable = false)
    private int paymentDay;

    @Column(name = "start_month", nullable = false)
    private LocalDate startMonth;

    @Column(nullable = false)
    private int periods;

    @Column(name = "frequency_months", nullable = false)
    private int frequencyMonths;

    @Column(name = "certainty_pct", nullable = false, precision = 5, scale = 2)
    private BigDecimal certaintyPct;

    @Column(length = 500)
    private String description;

    @Column(name = "declared_date")
    private LocalDate declaredDate;

    protected ForecastNeed() {
        // for JPA
    }

    public ForecastNeed(String code, Customer customer, Direction direction, String currency,
            BigDecimal amountPerPeriod, int paymentDay, LocalDate startMonth, int periods, int frequencyMonths,
            BigDecimal certaintyPct, String description, LocalDate declaredDate) {
        this.code = code;
        this.customer = customer;
        this.direction = direction;
        this.currency = currency;
        this.amountPerPeriod = amountPerPeriod;
        this.paymentDay = paymentDay;
        this.startMonth = startMonth;
        this.periods = periods;
        this.frequencyMonths = frequencyMonths;
        this.certaintyPct = certaintyPct;
        this.description = description;
        this.declaredDate = declaredDate;
    }

    public Long getId() {
        return id;
    }

    public String getCode() {
        return code;
    }

    public Customer getCustomer() {
        return customer;
    }

    public Direction getDirection() {
        return direction;
    }

    public String getCurrency() {
        return currency;
    }

    public BigDecimal getAmountPerPeriod() {
        return amountPerPeriod;
    }

    public int getPaymentDay() {
        return paymentDay;
    }

    public LocalDate getStartMonth() {
        return startMonth;
    }

    public int getPeriods() {
        return periods;
    }

    public int getFrequencyMonths() {
        return frequencyMonths;
    }

    public BigDecimal getCertaintyPct() {
        return certaintyPct;
    }

    public String getDescription() {
        return description;
    }

    public LocalDate getDeclaredDate() {
        return declaredDate;
    }
}
