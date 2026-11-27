package vn.radartygia.customer.entity;

import java.util.Locale;

/** loai chứng từ (spec 4.2 nghia_vu_tttm). */
public enum ObligationType {
    UPAS("UPAS L/C"),
    IL("L/C nhập"),
    ELC("L/C xuất"),
    DP("D/P"),
    DA("D/A"),
    TTR("TTr"),
    HD("Hợp đồng");

    private final String label;

    ObligationType(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    /** Accepts the spec codes case-insensitively (UPAS, IL, ELC, DP, DA, TTr, HD). */
    public static ObligationType fromCode(String value) {
        try {
            return valueOf(value.strip().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("loại phải là UPAS, IL, ELC, DP, DA, TTr hoặc HD", e);
        }
    }
}
