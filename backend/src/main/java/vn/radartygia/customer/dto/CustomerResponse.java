package vn.radartygia.customer.dto;

import java.time.Instant;
import vn.radartygia.customer.entity.Customer;
import vn.radartygia.user.entity.User;

/** Customer view; limits are plain decimal strings. */
public record CustomerResponse(Long id, String cif, String name, String segment, Long branchId, String branchCode,
        String branchName, Long primaryRmId, String primaryRmUsername, String primaryRmName,
        String mainRevenueCurrency, boolean usdLoanEligible, String derivativeLimitUsd, String fxLoanLimitUsd,
        Instant modifiedTime, String modifiedBy, long version) {

    public static CustomerResponse from(Customer c) {
        User rm = c.getPrimaryRm();
        return new CustomerResponse(c.getId(), c.getCif(), c.getName(), c.getSegment(), c.getBranch().getId(),
                c.getBranch().getCode(), c.getBranch().getName(), rm == null ? null : rm.getId(),
                rm == null ? null : rm.getUsername(), rm == null ? null : rm.getFullName(),
                c.getMainRevenueCurrency(), c.isUsdLoanEligible(), Decimals.plain(c.getDerivativeLimitUsd()),
                Decimals.plain(c.getFxLoanLimitUsd()), c.getModifiedTime(), c.getModifiedBy(), c.getVersion());
    }
}
