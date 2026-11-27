package vn.radartygia.gapcurve.entity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

/** One saved session of the USD/VND gap curve. Immutable once created (a new session = a new version). */
@Entity
@Table(name = "gap_curve_version")
@EntityListeners(AuditingEntityListener.class)
public class GapCurveVersion {

    public static final String BASE_CURRENCY = "USD";
    public static final String QUOTE_CURRENCY = "VND";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "base_currency", nullable = false, length = 3)
    private String baseCurrency = BASE_CURRENCY;

    @Column(name = "quote_currency", nullable = false, length = 3)
    private String quoteCurrency = QUOTE_CURRENCY;

    @Column(name = "data_date", nullable = false)
    private LocalDate dataDate;

    @Column(name = "spot_buy", nullable = false, precision = 19, scale = 6)
    private BigDecimal spotBuy;

    @Column(name = "spot_sell", nullable = false, precision = 19, scale = 6)
    private BigDecimal spotSell;

    @CreatedDate
    @Column(name = "created_time", nullable = false, updatable = false)
    private Instant createdTime;

    @CreatedBy
    @Column(name = "created_by", nullable = false, updatable = false, length = 50)
    private String createdBy;

    @OneToMany(mappedBy = "version", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("sortOrder ASC")
    private List<GapCurvePoint> points = new ArrayList<>();

    protected GapCurveVersion() {
        // for JPA
    }

    public GapCurveVersion(LocalDate dataDate, BigDecimal spotBuy, BigDecimal spotSell) {
        this.dataDate = dataDate;
        this.spotBuy = spotBuy;
        this.spotSell = spotSell;
    }

    public void addPoint(GapCurvePoint point) {
        point.attachTo(this);
        points.add(point);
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

    public BigDecimal getSpotBuy() {
        return spotBuy;
    }

    public BigDecimal getSpotSell() {
        return spotSell;
    }

    public Instant getCreatedTime() {
        return createdTime;
    }

    public String getCreatedBy() {
        return createdBy;
    }

    public List<GapCurvePoint> getPoints() {
        return points;
    }
}
