package vn.radartygia.customer.dto;

import java.time.LocalDate;
import vn.radartygia.customer.entity.Loan;
import vn.radartygia.customer.entity.PrincipalMode;

public record LoanResponse(Long id, Long customerId, String contractCode, String currency, String outstanding,
        String ratePct, int dayBasis, LocalDate disbursementDate, LocalDate maturityDate, int interestPeriodMonths,
        PrincipalMode principalMode, long version) {

    public static LoanResponse from(Loan l) {
        return new LoanResponse(l.getId(), l.getCustomer().getId(), l.getContractCode(), l.getCurrency(),
                Decimals.plain(l.getOutstanding()), Decimals.plain(l.getRatePct()), l.getDayBasis(),
                l.getDisbursementDate(), l.getMaturityDate(), l.getInterestPeriodMonths(), l.getPrincipalMode(),
                l.getVersion());
    }
}
