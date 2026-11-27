# ADR-0008: Năm vai trò, chi nhánh và lộ trình theo đặc tả "Điểm Tựa XNK"

- Status: Accepted
- Date: 2026-11-26

## Context
Người dùng giao bản đặc tả nghiệp vụ "Điểm Tựa XNK" v1.14 (`Dac_ta_nghiep_vu_va_chuc_nang_Diem_Tua_XNK (1).docx`) và yêu cầu làm tiếp các phần còn thiếu. Đặc tả dùng 5 vai trò (RM, lãnh đạo CN, TSC nhập, TSC duyệt, khách), trong khi hệ thống đang có 3 vai trò TSC/CN/KH. Quyền xem và báo giá của team KDNT tính theo chi nhánh (`ma_cn`).

Người dùng đã chốt các điểm sau (2026-11-26):
- Làm theo giai đoạn; **GĐ1 = nền tảng**: vai trò và chi nhánh, dữ liệu nguồn (nhập tay hoặc Excel), bộ tính forward.
- Dùng **đúng 5 vai trò**. **Cả TSC_NHAP và TSC_DUYET đều có toàn quyền**, kể cả quản trị người dùng và phân quyền. Tài khoản TSC cũ chuyển thành TSC_NHAP, CN thành RM.
- **Bảng giá vốn và Đường cong gap đã có thì giữ nguyên** (không thêm trình/duyệt hai người, không gộp thành bảng giá USD+EUR, không thêm đường cong EUR). Điều này thay cho câu trả lời "chuyển sang đúng đặc tả" mà người dùng chọn trước đó.
- Khoản bằng **EUR**: không định giá forward, hiển thị "Ngoại tệ khác — chuyển Treasury báo giá" (theo R0 / mục 6.5 cho ngoại tệ chưa có bảng giá).
- Màn nhập tay hay chỉ nạp Excel: người dùng để agent tự đánh giá. Khách hàng ở đây là khách hàng doanh nghiệp.
- Không đổi tên sản phẩm. Không thêm lại tab "Lịch sử tỷ giá". Không làm khóa đăng nhập sau 5 lần sai (người dùng không chọn các mục này).

## Decision
- `Role` = `TSC_NHAP`, `TSC_DUYET` (head office: `isHeadOffice()`, ngầm có mọi quyền, không chỉnh trong ma trận), `RM`, `LD_CN` (`requiresBranch()`), `KH`.
  - Quy tắc phân cấp áp cho cả hai vai trò TSC: chỉ head office được thao tác trên tài khoản head office hoặc cấp vai trò head office. Không ai được khóa hoặc hạ quyền head office cuối cùng đang hoạt động (đếm cả hai vai trò).
  - Maker-checker (người duyệt khác người nhập) sẽ kiểm ở từng thao tác duyệt, không dựa vào vai trò.
- Bảng `branch`: code = ma_cn viết hoa, unique; name; region BAC/TRUNG/NAM; status ACTIVE/INACTIVE; có audit columns và version. Chi nhánh chỉ được ngừng hoạt động, không xóa.
  - Thêm cột `app_user.branch_id`. RM và LD_CN bắt buộc có chi nhánh đang hoạt động (kiểm ở service, lỗi `BRANCH_REQUIRED`/`BRANCH_INACTIVE`). Các vai trò khác luôn bị xóa chi nhánh.
  - `PATCH /users/{id}/role` nhận `{role, branchId}`.
- Quyền mới `BRANCH_MANAGE`. `GET /branches` cần `BRANCH_MANAGE` hoặc `USER_VIEW`.
- LD_CN khởi tạo với các quyền xem giống RM (V7).
- Bộ tính forward (`pricing.domain`) viết bằng Java thuần, chỉ dùng BigDecimal, kiểm thử bằng các ví dụ trong đặc tả (mục 6.1–6.4, 7, 9.1–9.4). Spot và gap lấy từ phiên gap USD đang hiệu lực.

## Consequences
- Tài khoản RM được chuyển từ CN chưa có chi nhánh. TSC phải gán chi nhánh trước khi các màn theo chi nhánh (radar, khách hàng) hiển thị dữ liệu cho họ.
- Spring authority đổi thành `ROLE_TSC_NHAP|ROLE_TSC_DUYET|ROLE_RM|ROLE_LD_CN|ROLE_KH`. Code không dùng tên vai trò để phân quyền nên không bị ảnh hưởng.
- Bảng giá đang có hiệu lực ngay khi lưu, khác đặc tả (đặc tả yêu cầu duyệt hai người). Đây là lệch có chủ đích theo quyết định của người dùng. Sau này muốn đổi thì cần ADR mới.
