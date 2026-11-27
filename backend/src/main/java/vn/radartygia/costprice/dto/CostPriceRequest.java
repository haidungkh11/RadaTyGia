package vn.radartygia.costprice.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.time.LocalDate;

/**
 * Create / update payload. Prices are decimal <b>strings</b> (e.g. {@code "25350.5"}) so no precision is lost in
 * JSON; at most 13 integer and 6 fraction digits (NUMERIC(19,6)). Extra precision is rejected, never rounded.
 *
 * @param version required on update (optimistic locking); ignored on create
 */
public record CostPriceRequest(
        @NotBlank @Pattern(regexp = "^[A-Za-z]{3}$", message = "Mã ngoại tệ gồm 3 chữ cái (ISO 4217)") String baseCurrency,
        @NotNull LocalDate dataDate,
        @NotBlank @Pattern(regexp = PRICE, message = PRICE_MESSAGE) String bankBuyPrice,
        @NotBlank @Pattern(regexp = PRICE, message = PRICE_MESSAGE) String bankSellPrice,
        Long version) {

    static final String PRICE = "^\\d{1,13}(\\.\\d{1,6})?$";
    static final String PRICE_MESSAGE = "Số dương, dùng dấu chấm thập phân, tối đa 6 chữ số sau dấu chấm";
}
