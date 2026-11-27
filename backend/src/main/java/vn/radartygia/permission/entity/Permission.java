package vn.radartygia.permission.entity;

/**
 * Application permissions. Codes are persisted in {@code role_permission} and sent to the frontend — never rename a
 * constant without a migration. {@code grantable = false} means only head-office roles (TSC_NHAP / TSC_DUYET) can ever hold it.
 */
public enum Permission {

    DASHBOARD_VIEW("Chung", "Xem dashboard", true),

    COST_PRICE_VIEW("Giá vốn", "Xem bảng giá vốn", true),
    COST_PRICE_MANAGE("Giá vốn", "Thêm / sửa / xóa giá vốn", true),
    GAP_CURVE_VIEW("Gap lãi suất", "Xem đường cong gap lãi suất", true),
    GAP_CURVE_MANAGE("Gap lãi suất", "Nạp file / cập nhật đường cong gap", true),

    USER_VIEW("Người dùng", "Xem danh sách người dùng", true),
    USER_CREATE("Người dùng", "Tạo người dùng", true),
    USER_UPDATE("Người dùng", "Sửa thông tin người dùng", true),
    USER_ROLE_ASSIGN("Người dùng", "Đổi quyền người dùng", true),
    USER_LOCK("Người dùng", "Khóa / mở khóa tài khoản", true),
    USER_PASSWORD_RESET("Người dùng", "Đặt lại mật khẩu", true),

    BRANCH_MANAGE("Danh mục", "Quản lý chi nhánh", true),
    REFERENCE_DATA_MANAGE("Danh mục", "Quản lý ngày nghỉ, giá niêm yết", true),

    CUSTOMER_VIEW("Khách hàng", "Xem khách hàng, nghĩa vụ, khoản vay (theo chi nhánh)", true),
    CUSTOMER_MANAGE("Khách hàng", "Thêm / sửa / xóa khách hàng, nghĩa vụ, khoản vay", true),
    DATA_IMPORT("Khách hàng", "Nạp dữ liệu nguồn từ file Excel", true),

    AUDIT_VIEW("Hệ thống", "Xem nhật ký thao tác", true),
    ROLE_PERMISSION_MANAGE("Hệ thống", "Cấu hình phân quyền", false);

    private final String group;
    private final String label;
    private final boolean grantable;

    Permission(String group, String label, boolean grantable) {
        this.group = group;
        this.label = label;
        this.grantable = grantable;
    }

    public String group() {
        return group;
    }

    public String label() {
        return label;
    }

    /** Whether the permission may be granted to non-head-office roles. */
    public boolean grantable() {
        return grantable;
    }

    /** Spring Security authority name (no ROLE_ prefix). */
    public String authority() {
        return name();
    }
}
