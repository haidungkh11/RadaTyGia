package vn.radartygia.customer.dto;

/** Decimal-string patterns shared by the customer DTOs (no exponent, no thousands separators, "." decimal). */
public final class Decimals {

    /** Foreign-currency amount, NUMERIC(19,2). */
    public static final String AMOUNT = "^\\d{1,17}(\\.\\d{1,2})?$";
    public static final String AMOUNT_MESSAGE = "Số dương, dấu chấm thập phân, tối đa 2 chữ số sau dấu chấm";
    /** Exchange rate, NUMERIC(19,6). */
    public static final String RATE = "^\\d{1,13}(\\.\\d{1,6})?$";
    public static final String RATE_MESSAGE = "Số dương, dấu chấm thập phân, tối đa 6 chữ số sau dấu chấm";
    /** Percentage per year, NUMERIC(9,4). */
    public static final String PCT = "^\\d{1,5}(\\.\\d{1,4})?$";
    public static final String PCT_MESSAGE = "Phần trăm, dấu chấm thập phân, tối đa 4 chữ số sau dấu chấm";

    private Decimals() {
    }

    public static String plain(java.math.BigDecimal value) {
        return value == null ? null : value.toPlainString();
    }
}
