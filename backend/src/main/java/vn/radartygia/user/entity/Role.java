package vn.radartygia.user.entity;

/**
 * Application roles (ADR-0008). Self-registered users always get {@link #KH}. Both head-office roles implicitly hold
 * every permission; what the other roles may do is defined by the role_permission matrix. Maker-checker (four-eyes)
 * is enforced per approval operation ("approver differs from maker"), not by the role itself.
 */
public enum Role {
    /** Trụ sở chính — người nhập (maker). Head office; always holds every permission. */
    TSC_NHAP("TSC nhập", true, false),
    /** Trụ sở chính — người duyệt (checker). Head office; always holds every permission. */
    TSC_DUYET("TSC duyệt", true, false),
    /** Cán bộ đầu mối kinh doanh ngoại tệ (KDNT) của chi nhánh; works on every customer of their branch. */
    RM("Cán bộ KDNT chi nhánh", false, true),
    /** Lãnh đạo chi nhánh — view only, whole branch. */
    LD_CN("Lãnh đạo chi nhánh", false, true),
    /** Khách hàng doanh nghiệp. */
    KH("Khách hàng", false, false);

    private final String label;
    private final boolean headOffice;
    private final boolean requiresBranch;

    Role(String label, boolean headOffice, boolean requiresBranch) {
        this.label = label;
        this.headOffice = headOffice;
        this.requiresBranch = requiresBranch;
    }

    public String label() {
        return label;
    }

    /** TSC_NHAP / TSC_DUYET: implicit all permissions, not editable in the matrix. */
    public boolean isHeadOffice() {
        return headOffice;
    }

    /** RM / LD_CN must be assigned to a branch (ma_cn). */
    public boolean requiresBranch() {
        return requiresBranch;
    }

    public String authority() {
        return "ROLE_" + name();
    }
}
