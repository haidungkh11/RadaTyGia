package vn.radartygia.refdata.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;

/** lich_su_ty_gia(_eur): listed NH mua / NH bán of a currency against VND on a day. Used only to look up S₀. */
@Entity
@Table(name = "listed_rate")
public class ListedRate {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 3)
    private String currency;

    @Column(name = "rate_date", nullable = false)
    private LocalDate rateDate;

    @Column(name = "bank_buy", nullable = false, precision = 19, scale = 6)
    private BigDecimal bankBuy;

    @Column(name = "bank_sell", nullable = false, precision = 19, scale = 6)
    private BigDecimal bankSell;

    @Column(length = 100)
    private String source;

    protected ListedRate() {
        // for JPA
    }

    public ListedRate(String currency, LocalDate rateDate, BigDecimal bankBuy, BigDecimal bankSell, String source) {
        this.currency = currency;
        this.rateDate = rateDate;
        this.bankBuy = bankBuy;
        this.bankSell = bankSell;
        this.source = source;
    }

    public Long getId() {
        return id;
    }

    public String getCurrency() {
        return currency;
    }

    public LocalDate getRateDate() {
        return rateDate;
    }

    public BigDecimal getBankBuy() {
        return bankBuy;
    }

    public BigDecimal getBankSell() {
        return bankSell;
    }

    public String getSource() {
        return source;
    }
}
