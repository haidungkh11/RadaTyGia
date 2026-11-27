package vn.radartygia.customer.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;

/** lich_su_fx: monthly volume (USD) and profit (VND) per customer, direction (BUY/SELL) and type (SPOT/FORWARD). */
@Entity
@Table(name = "fx_history")
public class FxHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private int year;

    @Column(nullable = false)
    private int month;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "customer_id", nullable = false)
    private Customer customer;

    @Column(nullable = false, length = 10)
    private String direction;

    @Column(name = "deal_type", nullable = false, length = 10)
    private String dealType;

    @Column(name = "volume_usd", nullable = false, precision = 19, scale = 2)
    private BigDecimal volumeUsd;

    @Column(name = "profit_vnd", nullable = false, precision = 19, scale = 0)
    private BigDecimal profitVnd;

    protected FxHistory() {
        // for JPA
    }

    public FxHistory(int year, int month, Customer customer, String direction, String dealType, BigDecimal volumeUsd,
            BigDecimal profitVnd) {
        this.year = year;
        this.month = month;
        this.customer = customer;
        this.direction = direction;
        this.dealType = dealType;
        this.volumeUsd = volumeUsd;
        this.profitVnd = profitVnd;
    }

    public Long getId() {
        return id;
    }

    public int getYear() {
        return year;
    }

    public int getMonth() {
        return month;
    }

    public Customer getCustomer() {
        return customer;
    }

    public String getDirection() {
        return direction;
    }

    public String getDealType() {
        return dealType;
    }

    public BigDecimal getVolumeUsd() {
        return volumeUsd;
    }

    public BigDecimal getProfitVnd() {
        return profitVnd;
    }
}
