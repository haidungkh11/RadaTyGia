package vn.radartygia.pricing.domain;

import java.math.BigDecimal;
import java.util.Objects;

/** One tenor of the effective gap curve: days and gap mua / bán in %/năm (e.g. {@code 2.1927} = 2,1927%/năm). */
public record CurvePoint(int days, BigDecimal gapBuyPct, BigDecimal gapSellPct) {

    public CurvePoint {
        if (days <= 0) {
            throw new IllegalArgumentException("days must be positive");
        }
        Objects.requireNonNull(gapBuyPct);
        Objects.requireNonNull(gapSellPct);
    }

    public BigDecimal gapFor(Side side) {
        return side == Side.CUSTOMER_BUYS ? gapSellPct : gapBuyPct;
    }
}
