package vn.radartygia.customer.entity;

/** tra_goc: BULLET = cuoi_ky, AMORTIZING = deu_moi_ky. */
public enum PrincipalMode {
    BULLET("cuoi_ky", "Gốc cuối kỳ"),
    AMORTIZING("deu_moi_ky", "Gốc đều mỗi kỳ");

    private final String code;
    private final String label;

    PrincipalMode(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String code() {
        return code;
    }

    public String label() {
        return label;
    }

    public static PrincipalMode fromCode(String value) {
        for (PrincipalMode m : values()) {
            if (m.code.equalsIgnoreCase(value) || m.name().equalsIgnoreCase(value)) {
                return m;
            }
        }
        throw new IllegalArgumentException("trả gốc phải là cuoi_ky hoặc deu_moi_ky");
    }
}
