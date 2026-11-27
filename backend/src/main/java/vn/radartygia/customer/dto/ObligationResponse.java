package vn.radartygia.customer.dto;

import java.time.LocalDate;
import vn.radartygia.customer.entity.Direction;
import vn.radartygia.customer.entity.ObligationType;
import vn.radartygia.customer.entity.TradeObligation;

/**
 * {@code obligation} = nghĩa vụ A (spec 7): the document amount, or for UPAS amount × (1 + lãi × ngày / 360).
 */
public record ObligationResponse(Long id, Long customerId, String code, ObligationType type, Direction direction,
        String currency, String amount, String obligation, LocalDate issueDate, LocalDate paymentDate,
        String upasRatePct, Integer financedDays, String linkedContract, String counterparty, String issueRate,
        String issueForwardRate, String planRate, long version) {

    public static ObligationResponse from(TradeObligation o, java.math.BigDecimal obligation) {
        return new ObligationResponse(o.getId(), o.getCustomer().getId(), o.getCode(), o.getType(), o.getDirection(),
                o.getCurrency(), Decimals.plain(o.getAmount()), Decimals.plain(obligation), o.getIssueDate(),
                o.getPaymentDate(), Decimals.plain(o.getUpasRatePct()), o.getFinancedDays(), o.getLinkedContract(),
                o.getCounterparty(), Decimals.plain(o.getIssueRate()), Decimals.plain(o.getIssueForwardRate()),
                Decimals.plain(o.getPlanRate()), o.getVersion());
    }
}
