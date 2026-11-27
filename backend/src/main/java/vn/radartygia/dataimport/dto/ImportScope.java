package vn.radartygia.dataimport.dto;

import java.util.List;
import java.util.Optional;

/**
 * Where a workbook is imported (user decision 2026-11-26): tables that have their own manual-entry screen are imported
 * on that screen; the "Nạp dữ liệu" screen keeps only the Excel-only tables. A sheet belonging to another scope is
 * reported as ignored with the screen to use.
 */
public enum ImportScope {
    /** Màn Nạp dữ liệu: tables without a manual-entry screen. */
    SOURCE_DATA("Nạp dữ liệu", "mau_nap_du_lieu.xlsx",
            List.of("nhu_cau_du_kien", "giao_dich", "lich_su_fx", "chinh_sach", "lich_su_ty_gia", "lich_su_ty_gia_eur")),
    /** Màn Khách hàng: customers plus their obligations and loans (also entered on the customer profile). */
    CUSTOMERS("Khách hàng", "mau_khach_hang.xlsx", List.of("khach_hang", "nghia_vu_tttm", "khoan_vay")),
    /** Màn Ngày nghỉ. */
    HOLIDAYS("Ngày nghỉ", "mau_ngay_nghi.xlsx", List.of("ngay_nghi")),
    /** Màn Chi nhánh: upsert by ma_cn, never deletes. */
    BRANCHES("Chi nhánh", "mau_chi_nhanh.xlsx", List.of("chi_nhanh"));

    private final String screen;
    private final String templateFileName;
    private final List<String> sheets;

    ImportScope(String screen, String templateFileName, List<String> sheets) {
        this.screen = screen;
        this.templateFileName = templateFileName;
        this.sheets = sheets;
    }

    public String screen() {
        return screen;
    }

    public String templateFileName() {
        return templateFileName;
    }

    public List<String> sheets() {
        return sheets;
    }

    public boolean contains(String sheet) {
        return sheets.contains(sheet);
    }

    public static Optional<ImportScope> ofSheet(String sheet) {
        for (ImportScope s : values()) {
            if (s.contains(sheet)) {
                return Optional.of(s);
            }
        }
        return Optional.empty();
    }
}
