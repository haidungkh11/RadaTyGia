package vn.radartygia.pricing.domain;

/**
 * A business reason why a price cannot be computed (spec error PRICING / UNSUPPORTED). {@code code} is stable; the
 * message is safe Vietnamese text for the user. Callers translate it into an API error.
 */
public class PricingException extends RuntimeException {

    public static final String OUT_OF_CURVE = "PRICING_OUT_OF_CURVE";
    public static final String VALUE_DATE_NOT_AFTER_SPOT = "PRICING_VALUE_DATE";
    public static final String INVALID_INPUT = "PRICING_INVALID_INPUT";

    private final String code;

    public PricingException(String code, String message) {
        super(message);
        this.code = code;
    }

    public String code() {
        return code;
    }
}
