package vn.radartygia.customer.dto;

import java.time.LocalDate;
import vn.radartygia.customer.entity.FxDeal;

public record FxDealResponse(Long id, String dealNo, String product, String customerSide, String currency,
        String amount, String rate, LocalDate tradeDate, LocalDate valueDate, String obligationRef) {

    public static FxDealResponse from(FxDeal d) {
        return new FxDealResponse(d.getId(), d.getDealNo(), d.getProduct(), d.getCustomerSide(), d.getCurrency(),
                Decimals.plain(d.getAmount()), Decimals.plain(d.getRate()), d.getTradeDate(), d.getValueDate(),
                d.getObligationRef());
    }
}
