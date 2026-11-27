package vn.radartygia.customer.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Create / update a customer (khach_hang). {@code primaryRmId} must be an active RM of the same branch (optional).
 * Limits are USD decimal strings. {@code version} is required on update.
 */
public record CustomerRequest(
        @NotBlank @Pattern(regexp = "^[A-Za-z0-9._-]{1,30}$", message = "1-30 ký tự: chữ, số, . _ -") String cif,
        @NotBlank @Size(max = 200) String name,
        @NotBlank @Size(max = 20) String segment,
        @NotNull Long branchId,
        Long primaryRmId,
        @NotBlank @Pattern(regexp = "^[A-Za-z]{3}$", message = "Mã tiền tệ gồm 3 chữ cái") String mainRevenueCurrency,
        boolean usdLoanEligible,
        @NotBlank @Pattern(regexp = Decimals.AMOUNT, message = Decimals.AMOUNT_MESSAGE) String derivativeLimitUsd,
        @Pattern(regexp = Decimals.AMOUNT, message = Decimals.AMOUNT_MESSAGE) String fxLoanLimitUsd,
        Long version) {
}
