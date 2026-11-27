package vn.radartygia.gapcurve.service;

import org.springframework.web.multipart.MultipartFile;
import vn.radartygia.gapcurve.dto.GapCurveDraft;

/** Import (.xlsx / .csv → draft, nothing saved) and template export (.xlsx prefilled with the effective session). */
public interface GapCurveFileService {

    long MAX_FILE_BYTES = 1024 * 1024;

    /** Parses an uploaded file; problems are reported per cell/line as 400 IMPORT_INVALID with {@code errors[]}. */
    GapCurveDraft parse(MultipartFile file);

    /** Excel template with sheets {@code ty_gia} and {@code duong_cong_gap}. */
    byte[] template();
}
