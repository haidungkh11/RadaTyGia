package vn.radartygia.gapcurve.entity;

import java.util.Arrays;
import java.util.Optional;

/** The 10 fixed tenors of the gap curve, in display order, with their day counts. */
public enum Tenor {
    ON("ON", 1),
    W1("1W", 7),
    W2("2W", 14),
    W3("3W", 21),
    M1("1M", 30),
    M2("2M", 61),
    M3("3M", 91),
    M6("6M", 182),
    M9("9M", 273),
    Y1("1Y", 365);

    private final String code;
    private final int days;

    Tenor(String code, int days) {
        this.code = code;
        this.days = days;
    }

    /** Code shown to users and stored in the database (e.g. "1W"). */
    public String code() {
        return code;
    }

    public int days() {
        return days;
    }

    public static Optional<Tenor> fromCode(String code) {
        if (code == null) {
            return Optional.empty();
        }
        String c = code.strip().toUpperCase();
        return Arrays.stream(values()).filter(t -> t.code.equals(c)).findFirst();
    }
}
