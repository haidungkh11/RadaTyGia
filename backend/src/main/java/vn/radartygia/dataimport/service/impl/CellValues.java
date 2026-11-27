package vn.radartygia.dataimport.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Parsing of cell texts in source-data workbooks (spec 4.3). Pure functions; every failure is an
 * {@link IllegalArgumentException} with a safe Vietnamese message that the importer prefixes with the cell position.
 * <ul>
 *   <li>Numbers: "1234.5", "2,15", "1.234,5", "1,234.5". With both separators the last one is the decimal mark; a lone
 *       "," is the decimal mark; a lone "." is the decimal point. Extra decimals are rejected, never rounded.</li>
 *   <li>Dates: yyyy-mm-dd, dd/mm/yyyy (also d/m/yyyy) or an Excel serial day number.</li>
 *   <li>Booleans: Có / Không, co / khong, true / false, 1 / 0, x / (empty = no).</li>
 * </ul>
 */
final class CellValues {

    private static final Pattern PLAIN = Pattern.compile("^-?\\d+(\\.\\d+)?$");
    private static final DateTimeFormatter VN_DATE =
            DateTimeFormatter.ofPattern("d/M/uuuu").withResolverStyle(java.time.format.ResolverStyle.STRICT);
    /** Excel day 0 (1900 date system, after the 1900 leap-year bug for serials ≥ 61). */
    private static final LocalDate EXCEL_EPOCH = LocalDate.of(1899, 12, 30);

    private CellValues() {
    }

    static BigDecimal decimal(String raw, int maxScale) {
        String s = raw.strip().replace(" ", "").replace(" ", "");
        int lastDot = s.lastIndexOf('.');
        int lastComma = s.lastIndexOf(',');
        if (lastDot >= 0 && lastComma >= 0) {
            if (lastComma > lastDot) {
                s = s.replace(".", "").replace(',', '.');
            } else {
                s = s.replace(",", "");
            }
        } else if (lastComma >= 0) {
            s = s.indexOf(',') != lastComma ? thousands(s, ',', raw) : s.replace(',', '.');
        } else if (lastDot >= 0 && s.indexOf('.') != lastDot) {
            s = thousands(s, '.', raw);
        }
        if (!PLAIN.matcher(s).matches()) {
            throw new IllegalArgumentException("không phải số: \"" + raw + "\"");
        }
        BigDecimal value = new BigDecimal(s);
        BigDecimal stripped = value.stripTrailingZeros();
        if (stripped.scale() > maxScale) {
            throw new IllegalArgumentException(maxScale == 0
                    ? "phải là số nguyên: \"" + raw + "\""
                    : "tối đa " + maxScale + " chữ số thập phân: \"" + raw + "\"");
        }
        return value.setScale(maxScale, RoundingMode.UNNECESSARY);
    }

    /** "5.000.000" / "5,000,000": the repeated separator groups thousands (groups of exactly 3 digits). */
    private static String thousands(String s, char separator, String raw) {
        String quoted = Pattern.quote(String.valueOf(separator));
        if (!s.matches("^-?\\d{1,3}(" + quoted + "\\d{3})+$")) {
            throw new IllegalArgumentException("số không hợp lệ \"" + raw + "\"");
        }
        return s.replace(String.valueOf(separator), "");
    }

    static BigDecimal positive(String raw, int maxScale) {
        BigDecimal v = decimal(raw, maxScale);
        if (v.signum() <= 0) {
            throw new IllegalArgumentException("phải lớn hơn 0");
        }
        return v;
    }

    static BigDecimal nonNegative(String raw, int maxScale) {
        BigDecimal v = decimal(raw, maxScale);
        if (v.signum() < 0) {
            throw new IllegalArgumentException("không được âm");
        }
        return v;
    }

    static int integer(String raw, int min, int max) {
        BigDecimal v = decimal(raw, 0);
        int i;
        try {
            i = v.intValueExact();
        } catch (ArithmeticException e) {
            throw new IllegalArgumentException("số quá lớn: \"" + raw + "\"", e);
        }
        if (i < min || i > max) {
            throw new IllegalArgumentException("phải từ " + min + " đến " + max);
        }
        return i;
    }

    static LocalDate date(String raw) {
        String s = raw.strip();
        try {
            if (s.matches("^\\d{4}-\\d{2}-\\d{2}$")) {
                return LocalDate.parse(s);
            }
            if (s.matches("^\\d{1,2}/\\d{1,2}/\\d{4}$")) {
                return LocalDate.parse(s, VN_DATE);
            }
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("ngày không tồn tại: \"" + raw + "\"", e);
        }
        if (s.matches("^\\d{4,5}(\\.0+)?$")) {
            int serial = Integer.parseInt(s.replaceAll("\\.0+$", ""));
            if (serial >= 61 && serial <= 80000) {
                return EXCEL_EPOCH.plusDays(serial);
            }
        }
        throw new IllegalArgumentException("ngày phải dạng yyyy-mm-dd hoặc dd/mm/yyyy: \"" + raw + "\"");
    }

    static boolean bool(String raw) {
        String s = raw == null ? "" : raw.strip().toLowerCase(Locale.ROOT);
        return switch (s) {
            case "có", "co", "true", "1", "x", "yes", "y" -> true;
            case "", "không", "khong", "false", "0", "no", "n" -> false;
            default -> throw new IllegalArgumentException("phải là Có hoặc Không: \"" + raw + "\"");
        };
    }

    static String currency(String raw, boolean allowVnd) {
        String c = raw.strip().toUpperCase(Locale.ROOT);
        try {
            java.util.Currency.getInstance(c);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("mã tiền tệ không hợp lệ: \"" + raw + "\"", e);
        }
        if (!allowVnd && "VND".equals(c)) {
            throw new IllegalArgumentException("phải là ngoại tệ (khác VND)");
        }
        return c;
    }

    static String text(String raw, int maxLength) {
        String s = raw.strip();
        if (s.length() > maxLength) {
            throw new IllegalArgumentException("tối đa " + maxLength + " ký tự");
        }
        return s;
    }
}
