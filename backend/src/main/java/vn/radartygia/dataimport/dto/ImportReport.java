package vn.radartygia.dataimport.dto;

import java.util.List;

/** Whole-file result. {@code applied} is true only after a successful load. */
public record ImportReport(String fileName, List<SheetReport> sheets, int totalErrors, boolean applied) {

    public boolean hasErrors() {
        return totalErrors > 0;
    }
}
