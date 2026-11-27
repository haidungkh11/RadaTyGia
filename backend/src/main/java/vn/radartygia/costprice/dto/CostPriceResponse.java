package vn.radartygia.costprice.dto;

import java.time.Instant;
import java.time.LocalDate;
import vn.radartygia.costprice.entity.CostPrice;

/** Prices are serialized as plain decimal strings; the client must not parse them into floating point. */
public record CostPriceResponse(Long id, String baseCurrency, String quoteCurrency, LocalDate dataDate,
        String bankBuyPrice, String bankSellPrice, Instant createdTime, String createdBy, Instant modifiedTime,
        String modifiedBy, long version) {

    public static CostPriceResponse from(CostPrice c) {
        return new CostPriceResponse(c.getId(), c.getBaseCurrency(), c.getQuoteCurrency(), c.getDataDate(),
                c.getBankBuyPrice().toPlainString(), c.getBankSellPrice().toPlainString(), c.getCreatedTime(),
                c.getCreatedBy(), c.getModifiedTime(), c.getModifiedBy(), c.getVersion());
    }
}
