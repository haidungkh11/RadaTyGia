package vn.radartygia.audit.entity;

/** Audited actions. Codes are persisted — never rename without a migration. */
public enum AuditAction {
    USER_REGISTERED("Tự đăng ký tài khoản"),
    USER_CREATED("Tạo người dùng"),
    USER_UPDATED("Sửa thông tin người dùng"),
    USER_ROLE_CHANGED("Đổi quyền"),
    USER_LOCKED("Khóa tài khoản"),
    USER_UNLOCKED("Mở khóa tài khoản"),
    USER_PASSWORD_RESET("Đặt lại mật khẩu"),
    PROFILE_UPDATED("Cập nhật hồ sơ cá nhân"),
    PASSWORD_CHANGED("Đổi mật khẩu cá nhân"),
    ROLE_PERMISSIONS_UPDATED("Cập nhật phân quyền"),
    COST_PRICE_CREATED("Thêm giá vốn"),
    COST_PRICE_UPDATED("Cập nhật giá vốn"),
    COST_PRICE_DELETED("Xóa giá vốn"),
    GAP_CURVE_UPDATED("Cập nhật đường cong gap"),
    BRANCH_CREATED("Thêm chi nhánh"),
    BRANCH_UPDATED("Cập nhật chi nhánh"),
    CUSTOMER_CREATED("Thêm khách hàng"),
    CUSTOMER_UPDATED("Cập nhật khách hàng"),
    CUSTOMER_DELETED("Xóa khách hàng"),
    OBLIGATION_CREATED("Thêm nghĩa vụ TTTM"),
    OBLIGATION_UPDATED("Cập nhật nghĩa vụ TTTM"),
    OBLIGATION_DELETED("Xóa nghĩa vụ TTTM"),
    LOAN_CREATED("Thêm khoản vay"),
    LOAN_UPDATED("Cập nhật khoản vay"),
    LOAN_DELETED("Xóa khoản vay"),
    HOLIDAY_CREATED("Thêm ngày nghỉ"),
    HOLIDAY_DELETED("Xóa ngày nghỉ"),
    DATA_IMPORTED("Nạp dữ liệu nguồn");

    private final String label;

    AuditAction(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
