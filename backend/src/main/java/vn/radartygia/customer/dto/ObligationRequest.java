package vn.radartygia.customer.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import vn.radartygia.customer.entity.Direction;
import vn.radartygia.customer.entity.ObligationType;

/**
 * nghia_vu_tttm entry. UPAS requires {@code upasRatePct} and {@code financedDays}. {@code issueRate} (S₀ nhập tay)
 * takes priority over the listed-rate lookup. {@code version} is required on update.
 */
public record ObligationRequest(
        @NotBlank @Pattern(regexp = "^[A-Za-z0-9./_-]{1,40}$", message = "1-40 ký tự: chữ, số, . / _ -") String code,
        @NotNull ObligationType type,
        @NotNull Direction direction,
        @NotBlank @Pattern(regexp = "^[A-Za-z]{3}$", message = "Mã ngoại tệ gồm 3 chữ cái") String currency,
        @NotBlank @Pattern(regexp = Decimals.AMOUNT, message = Decimals.AMOUNT_MESSAGE) String amount,
        @NotNull LocalDate issueDate,
        @NotNull LocalDate paymentDate,
        @Pattern(regexp = Decimals.PCT, message = Decimals.PCT_MESSAGE) String upasRatePct,
        @Min(1) @Max(3650) Integer financedDays,
        @Size(max = 40) String linkedContract,
        @Size(max = 200) String counterparty,
        @Pattern(regexp = Decimals.RATE, message = Decimals.RATE_MESSAGE) String issueRate,
        @Pattern(regexp = Decimals.RATE, message = Decimals.RATE_MESSAGE) String issueForwardRate,
        @Pattern(regexp = Decimals.RATE, message = Decimals.RATE_MESSAGE) String planRate,
        Long version) {
}
