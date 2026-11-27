package vn.radartygia.gapcurve.entity;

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

/** One tenor row of a gap curve version. */
@Entity
@Table(name = "gap_curve_point")
public class GapCurvePoint {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "version_id", nullable = false)
    private GapCurveVersion version;

    /** Stored as the display code ("1W"), see {@link Tenor#code()}. */
    @Column(nullable = false, length = 3)
    private String tenor;

    @Column(nullable = false)
    private int days;

    @Column(name = "sort_order", nullable = false)
    private short sortOrder;

    @Column(name = "gap_buy", nullable = false, precision = 9, scale = 4)
    private BigDecimal gapBuy;

    @Column(name = "gap_sell", nullable = false, precision = 9, scale = 4)
    private BigDecimal gapSell;

    @Column(name = "point_buy", nullable = false, precision = 15, scale = 0)
    private BigDecimal pointBuy;

    @Column(name = "point_sell", nullable = false, precision = 15, scale = 0)
    private BigDecimal pointSell;

    @Enumerated(EnumType.STRING)
    @Column(name = "buy_basis", nullable = false, length = 5)
    private Basis buyBasis;

    @Enumerated(EnumType.STRING)
    @Column(name = "sell_basis", nullable = false, length = 5)
    private Basis sellBasis;

    protected GapCurvePoint() {
        // for JPA
    }

    public GapCurvePoint(Tenor tenor, BigDecimal gapBuy, BigDecimal gapSell, BigDecimal pointBuy,
            BigDecimal pointSell, Basis buyBasis, Basis sellBasis) {
        this.tenor = tenor.code();
        this.days = tenor.days();
        this.sortOrder = (short) tenor.ordinal();
        this.gapBuy = gapBuy;
        this.gapSell = gapSell;
        this.pointBuy = pointBuy;
        this.pointSell = pointSell;
        this.buyBasis = buyBasis;
        this.sellBasis = sellBasis;
    }

    void attachTo(GapCurveVersion version) {
        this.version = version;
    }

    public GapCurveVersion getVersion() {
        return version;
    }

    public String getTenor() {
        return tenor;
    }

    public int getDays() {
        return days;
    }

    public BigDecimal getGapBuy() {
        return gapBuy;
    }

    public BigDecimal getGapSell() {
        return gapSell;
    }

    public BigDecimal getPointBuy() {
        return pointBuy;
    }

    public BigDecimal getPointSell() {
        return pointSell;
    }

    public Basis getBuyBasis() {
        return buyBasis;
    }

    public Basis getSellBasis() {
        return sellBasis;
    }
}
