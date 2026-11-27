package vn.radartygia.pricing.domain;

/**
 * Customer direction (spec 1.3 / 6.3). Labels are the only wording the UI may use.
 * <ul>
 *   <li>{@link #CUSTOMER_BUYS}: khách phải trả ngoại tệ → spot NH bán, đường cong gap bán, giá chào = giá vốn + NIM.</li>
 *   <li>{@link #CUSTOMER_SELLS}: khách phải thu ngoại tệ → spot NH mua, đường cong gap mua, giá chào = giá vốn − NIM.</li>
 * </ul>
 */
public enum Side {
    CUSTOMER_BUYS("Khách hàng mua kỳ hạn"),
    CUSTOMER_SELLS("Khách hàng bán kỳ hạn");

    private final String label;

    Side(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
