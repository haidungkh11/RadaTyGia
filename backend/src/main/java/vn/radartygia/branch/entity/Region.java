package vn.radartygia.branch.entity;

/** Khu vực (optional, used for report filters). */
public enum Region {
    BAC("Miền Bắc"),
    TRUNG("Miền Trung"),
    NAM("Miền Nam");

    private final String label;

    Region(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
