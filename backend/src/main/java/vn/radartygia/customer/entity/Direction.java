package vn.radartygia.customer.entity;

/** chieu: PAY = phai_tra (khách mua ngoại tệ kỳ hạn), RECEIVE = phai_thu (khách bán ngoại tệ kỳ hạn). */
public enum Direction {
    PAY("phai_tra", "Phải trả"),
    RECEIVE("phai_thu", "Phải thu");

    private final String code;
    private final String label;

    Direction(String code, String label) {
        this.code = code;
        this.label = label;
    }

    /** Spec / Excel code (phai_tra, phai_thu). */
    public String code() {
        return code;
    }

    public String label() {
        return label;
    }

    public static Direction fromCode(String value) {
        for (Direction d : values()) {
            if (d.code.equalsIgnoreCase(value) || d.name().equalsIgnoreCase(value)) {
                return d;
            }
        }
        throw new IllegalArgumentException("chiều phải là phai_tra hoặc phai_thu");
    }
}
