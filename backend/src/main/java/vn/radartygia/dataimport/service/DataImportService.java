package vn.radartygia.dataimport.service;

import java.util.List;
import org.springframework.web.multipart.MultipartFile;
import vn.radartygia.dataimport.dto.ImportReport;
import vn.radartygia.dataimport.dto.ImportScope;
import vn.radartygia.dataimport.dto.TableStatus;

/**
 * Workbook import. Each {@link ImportScope} handles its own sheets; other sheets are reported as ignored with the
 * screen to use.
 */
public interface DataImportService {

    long MAX_FILE_BYTES = 5L * 1024 * 1024;
    int MAX_ROWS_PER_SHEET = 20_000;

    /** Parses and checks the scope's sheets; nothing is written. */
    ImportReport validate(MultipartFile file, ImportScope scope, String actor);

    /**
     * Validates again and, only if there is no blocking error, loads every sheet of the scope in one transaction
     * (400 IMPORT_INVALID otherwise, with the cell errors). Audited as DATA_IMPORTED. The CUSTOMERS scope replaces
     * the obligation / loan tables of every branch, so it is restricted to head office (403 IMPORT_HEAD_OFFICE_ONLY).
     */
    ImportReport apply(MultipartFile file, ImportScope scope, String actor);

    /** Rows currently stored per table of the scope. */
    List<TableStatus> status(ImportScope scope);

    /** .xlsx with HUONG_DAN plus the scope's sheets filled with the data in use. */
    byte[] template(ImportScope scope);
}
