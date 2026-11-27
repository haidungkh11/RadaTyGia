package vn.radartygia.costprice.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedBy;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

/**
 * Giá vốn: bank buy / sell price in {@code quoteCurrency} (always VND) for 1 unit of {@code baseCurrency} on a data
 * date. Prices are exact decimals (NUMERIC(19,6)); never use floating point.
 */
@Entity
@Table(name = "cost_price")
@EntityListeners(AuditingEntityListener.class)
public class CostPrice {

    public static final String QUOTE_CURRENCY = "VND";
    /** Matches NUMERIC(19,6). Input is validated to <= 6 decimals, so scaling never rounds. */
    public static final int PRICE_SCALE = 6;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "base_currency", nullable = false, length = 3)
    private String baseCurrency;

    @Column(name = "quote_currency", nullable = false, length = 3)
    private String quoteCurrency = QUOTE_CURRENCY;

    @Column(name = "data_date", nullable = false)
    private LocalDate dataDate;

    @Column(name = "bank_buy_price", nullable = false, precision = 19, scale = 6)
    private BigDecimal bankBuyPrice;

    @Column(name = "bank_sell_price", nullable = false, precision = 19, scale = 6)
    private BigDecimal bankSellPrice;

    @CreatedDate
    @Column(name = "created_time", nullable = false, updatable = false)
    private Instant createdTime;

    @CreatedBy
    @Column(name = "created_by", nullable = false, updatable = false, length = 50)
    private String createdBy;

    @LastModifiedDate
    @Column(name = "modified_time", nullable = false)
    private Instant modifiedTime;

    @LastModifiedBy
    @Column(name = "modified_by", nullable = false, length = 50)
    private String modifiedBy;

    @Version
    @Column(nullable = false)
    private long version;

    protected CostPrice() {
        // for JPA
    }

    public CostPrice(String baseCurrency, LocalDate dataDate, BigDecimal bankBuyPrice, BigDecimal bankSellPrice) {
        update(baseCurrency, dataDate, bankBuyPrice, bankSellPrice);
    }

    public final void update(String baseCurrency, LocalDate dataDate, BigDecimal bankBuyPrice, BigDecimal bankSellPrice) {
        this.baseCurrency = baseCurrency;
        this.dataDate = dataDate;
        this.bankBuyPrice = bankBuyPrice.setScale(PRICE_SCALE, RoundingMode.UNNECESSARY);
        this.bankSellPrice = bankSellPrice.setScale(PRICE_SCALE, RoundingMode.UNNECESSARY);
    }

    /** Short, secret-free summary for the audit log. */
    public String summary() {
        return baseCurrency + "/" + quoteCurrency + " ngày " + dataDate + ": mua " + bankBuyPrice.toPlainString()
                + ", bán " + bankSellPrice.toPlainString();
    }

    public Long getId() {
        return id;
    }

    public String getBaseCurrency() {
        return baseCurrency;
    }

    public String getQuoteCurrency() {
        return quoteCurrency;
    }

    public LocalDate getDataDate() {
        return dataDate;
    }

    public BigDecimal getBankBuyPrice() {
        return bankBuyPrice;
    }

    public BigDecimal getBankSellPrice() {
        return bankSellPrice;
    }

    public Instant getCreatedTime() {
        return createdTime;
    }

    public String getCreatedBy() {
        return createdBy;
    }

    public Instant getModifiedTime() {
        return modifiedTime;
    }

    public String getModifiedBy() {
        return modifiedBy;
    }

    public long getVersion() {
        return version;
    }
}
