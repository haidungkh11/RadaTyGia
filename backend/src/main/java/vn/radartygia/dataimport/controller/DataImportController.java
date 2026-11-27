package vn.radartygia.dataimport.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import vn.radartygia.dataimport.dto.ImportReport;
import vn.radartygia.dataimport.dto.ImportScope;
import vn.radartygia.dataimport.dto.TableStatus;
import vn.radartygia.dataimport.service.DataImportService;

/**
 * Workbook import endpoints, one set per screen (user decision 2026-11-26):
 * <ul>
 *   <li>{@code /data-import} — Nạp dữ liệu (DATA_IMPORT): Excel-only tables.</li>
 *   <li>{@code /customers/import} — màn Khách hàng (CUSTOMER_MANAGE, head office): khach_hang, nghia_vu_tttm, khoan_vay.</li>
 *   <li>{@code /holidays/import} — màn Ngày nghỉ (REFERENCE_DATA_MANAGE): ngay_nghi.</li>
 * </ul>
 */
@RestController
@RequestMapping("/api/v1")
@Tag(name = "Data import")
@SecurityRequirement(name = "bearerAuth")
public class DataImportController {

    private static final MediaType XLSX =
            MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");

    private final DataImportService service;

    public DataImportController(DataImportService service) {
        this.service = service;
    }

    // ---------------------------------------------------------------- Nạp dữ liệu (Excel-only tables)

    @PostMapping(path = "/data-import/validate", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAuthority('DATA_IMPORT')")
    @Operation(summary = "Kiểm tra file dữ liệu nguồn (.xlsx ≤ 5 MB); không ghi gì")
    public ImportReport validate(@RequestParam("file") MultipartFile file, Authentication auth) {
        return service.validate(file, ImportScope.SOURCE_DATA, auth.getName());
    }

    @PostMapping(path = "/data-import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAuthority('DATA_IMPORT')")
    @Operation(summary = "Nạp dữ liệu nguồn nguyên khối (một lỗi thì không nạp phần nào)")
    public ImportReport apply(@RequestParam("file") MultipartFile file, Authentication auth) {
        return service.apply(file, ImportScope.SOURCE_DATA, auth.getName());
    }

    @GetMapping("/data-import/status")
    @PreAuthorize("hasAuthority('DATA_IMPORT')")
    @Operation(summary = "Dữ liệu đang dùng: số dòng mỗi bảng")
    public List<TableStatus> status() {
        return service.status(ImportScope.SOURCE_DATA);
    }

    @GetMapping("/data-import/template")
    @PreAuthorize("hasAuthority('DATA_IMPORT')")
    @Operation(summary = "Tải file mẫu (dữ liệu đang dùng)")
    public ResponseEntity<byte[]> template() {
        return xlsx(ImportScope.SOURCE_DATA);
    }

    // ---------------------------------------------------------------- Khách hàng

    @PostMapping(path = "/customers/import/validate", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAuthority('CUSTOMER_MANAGE')")
    @Operation(summary = "Kiểm tra file Excel khách hàng / nghĩa vụ / khoản vay; không ghi gì")
    public ImportReport validateCustomers(@RequestParam("file") MultipartFile file, Authentication auth) {
        return service.validate(file, ImportScope.CUSTOMERS, auth.getName());
    }

    @PostMapping(path = "/customers/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAuthority('CUSTOMER_MANAGE')")
    @Operation(summary = "Nạp Excel khách hàng (theo CIF), nghĩa vụ TTTM, khoản vay — chỉ Trụ sở chính")
    public ImportReport applyCustomers(@RequestParam("file") MultipartFile file, Authentication auth) {
        return service.apply(file, ImportScope.CUSTOMERS, auth.getName());
    }

    @GetMapping("/customers/import/template")
    @PreAuthorize("hasAuthority('CUSTOMER_MANAGE')")
    @Operation(summary = "Tải file mẫu khách hàng (dữ liệu đang dùng)")
    public ResponseEntity<byte[]> customersTemplate() {
        return xlsx(ImportScope.CUSTOMERS);
    }

    // ---------------------------------------------------------------- Ngày nghỉ

    @PostMapping(path = "/holidays/import/validate", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAuthority('REFERENCE_DATA_MANAGE')")
    @Operation(summary = "Kiểm tra file Excel ngày nghỉ; không ghi gì")
    public ImportReport validateHolidays(@RequestParam("file") MultipartFile file, Authentication auth) {
        return service.validate(file, ImportScope.HOLIDAYS, auth.getName());
    }

    @PostMapping(path = "/holidays/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAuthority('REFERENCE_DATA_MANAGE')")
    @Operation(summary = "Nạp Excel ngày nghỉ (thay toàn bộ bảng ngày nghỉ)")
    public ImportReport applyHolidays(@RequestParam("file") MultipartFile file, Authentication auth) {
        return service.apply(file, ImportScope.HOLIDAYS, auth.getName());
    }

    @GetMapping("/holidays/import/template")
    @PreAuthorize("hasAuthority('REFERENCE_DATA_MANAGE')")
    @Operation(summary = "Tải file mẫu ngày nghỉ (dữ liệu đang dùng)")
    public ResponseEntity<byte[]> holidaysTemplate() {
        return xlsx(ImportScope.HOLIDAYS);
    }

    // ---------------------------------------------------------------- Chi nhánh

    @PostMapping(path = "/branches/import/validate", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAuthority('BRANCH_MANAGE')")
    @Operation(summary = "Kiểm tra file Excel chi nhánh; không ghi gì")
    public ImportReport validateBranches(@RequestParam("file") MultipartFile file, Authentication auth) {
        return service.validate(file, ImportScope.BRANCHES, auth.getName());
    }

    @PostMapping(path = "/branches/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAuthority('BRANCH_MANAGE')")
    @Operation(summary = "Nạp Excel chi nhánh: thêm mới / cập nhật theo mã, không xóa chi nhánh")
    public ImportReport applyBranches(@RequestParam("file") MultipartFile file, Authentication auth) {
        return service.apply(file, ImportScope.BRANCHES, auth.getName());
    }

    @GetMapping("/branches/import/template")
    @PreAuthorize("hasAuthority('BRANCH_MANAGE')")
    @Operation(summary = "Tải file mẫu chi nhánh (dữ liệu đang dùng)")
    public ResponseEntity<byte[]> branchesTemplate() {
        return xlsx(ImportScope.BRANCHES);
    }

    private ResponseEntity<byte[]> xlsx(ImportScope scope) {
        return ResponseEntity.ok()
                .contentType(XLSX)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(scope.templateFileName()).build().toString())
                .body(service.template(scope));
    }
}
