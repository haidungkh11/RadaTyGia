package vn.radartygia.dataimport.dto;

import java.time.LocalDate;

/**
 * "Dữ liệu đang dùng": sheet / table name, label and current row count. For date series (listed rates) also the first
 * and last date loaded, so users can see whether the S₀ lookup covers their documents (null otherwise / when empty).
 */
public record TableStatus(String sheet, String label, long rows, LocalDate fromDate, LocalDate toDate) {

    public TableStatus(String sheet, String label, long rows) {
        this(sheet, label, rows, null, null);
    }
}
