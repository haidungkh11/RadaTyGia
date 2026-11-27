package vn.radartygia.dataimport.dto;

/** OK = valid, will be (or was) loaded; ERROR = blocking errors; IGNORED = sheet not handled by this import. */
public enum SheetStatus {
    OK,
    ERROR,
    IGNORED
}
