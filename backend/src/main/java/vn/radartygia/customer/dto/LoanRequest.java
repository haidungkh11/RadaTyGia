package vn.radartygia.customer.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.time.LocalDate;
import vn.radartygia.customer.entity.PrincipalMode;

/** khoan_vay entry. {@code dayBasis} 360 or 365. {@code version} is required on update. */
public record LoanRequest(
        @NotBlank @Pattern(regexp = "^[A-Za-z0-9./_-]{1,40}$", message = "1-40 ký tự: chữ, số, . / _ -") String contractCode,
        @NotBlank @Pattern(regexp = "^[A-Za-z]{3}$", message = "Mã tiền tệ gồm 3 chữ cái") String currency,
        @NotBlank @Pattern(regexp = Decimals.AMOUNT, message = Decimals.AMOUNT_MESSAGE) String outstanding,
        @NotBlank @Pattern(regexp = Decimals.PCT, message = Decimals.PCT_MESSAGE) String ratePct,
        @NotNull Integer dayBasis,
        @NotNull LocalDate disbursementDate,
        @NotNull LocalDate maturityDate,
        @NotNull @Min(1) @Max(12) Integer interestPeriodMonths,
        @NotNull PrincipalMode principalMode,
        Long version) {
}
