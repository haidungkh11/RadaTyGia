package vn.radartygia.dataimport.dto;

import java.util.List;

/**
 * Result of one sheet. {@code errors} are capped at 30 lines (spec 15.2) — {@code errorCount} is the real total.
 * {@code currentRows} = rows currently in the table that a load would replace (null for upserted / ignored sheets).
 */
public record SheetReport(String sheet, String label, int rows, SheetStatus status, int errorCount,
        List<String> errors, List<String> warnings, Long currentRows) {
}
