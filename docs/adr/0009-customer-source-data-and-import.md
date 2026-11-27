# ADR-0009: Dữ liệu nguồn khách hàng và nạp Excel (GĐ1c)

- Status: Accepted
- Date: 2026-11-26

## Context
Theo đặc tả "Điểm Tựa XNK" mục 4, mọi tính năng phía sau (radar, định giá, báo giá) cần dữ liệu nguồn. Người dùng giao cho agent quyết định bảng nào có màn nhập tay, bảng nào chỉ nạp Excel. Khách hàng ở đây là khách hàng doanh nghiệp. Ứng dụng không được tự sinh số liệu: dữ liệu giả lập chỉ vào hệ thống qua nhập tay hoặc nạp file.

## Decision
- **Bảng (V8):**
  - `customer` (khach_hang, gắn `branch`, người phụ trách chính `primary_rm_id`).
  - `trade_obligation` (nghia_vu_tttm), `forecast_need` (nhu_cau_du_kien), `loan` (khoan_vay), `fx_deal` (giao_dich, `obligation_ref` = ma_khoan, không đặt FK), `fx_history` (lich_su_fx), `hedge_policy` (chinh_sach).
  - `listed_rate` (lich_su_ty_gia và lich_su_ty_gia_eur, khóa theo currency + date), `market_holiday` (ngay_nghi).
  - Số tiền ngoại tệ dùng `NUMERIC(19,2)`, tỷ giá `NUMERIC(19,6)`, phần trăm `NUMERIC(9,4)` hoặc `(5,2)`.
- **Module:**
  - `customer`: khách hàng, nghĩa vụ, khoản vay có CRUD; các bảng còn lại chỉ đọc.
  - `refdata`: ngày nghỉ (CRUD) và giá niêm yết (đọc, phục vụ tra S₀).
  - `dataimport`: kiểm tra, nạp, xem trạng thái, tải file mẫu.
- **Nhập tay:** khách hàng, nghĩa vụ TTTM, khoản vay, ngày nghỉ (và chi nhánh). **Chỉ nạp Excel:** nhu cầu dự kiến, giao dịch, lịch sử FX, chính sách, giá niêm yết. Tham số sẽ có màn riêng (có duyệt) ở GĐ6.
- **Phạm vi dữ liệu (spec 3.4):**
  - Head office xem mọi chi nhánh. RM và LD_CN chỉ xem chi nhánh của mình; truy cập chi nhánh khác trả 403 `CUSTOMER_OUT_OF_BRANCH`. Vai trò khác bị từ chối.
  - Quyền tách bạch: `CUSTOMER_VIEW` (mặc định cấp cho RM và LD_CN), `CUSTOMER_MANAGE`, `DATA_IMPORT`, `REFERENCE_DATA_MANAGE` (mặc định chỉ head office).
- **Nạp Excel (spec 4.3):**
  - Chỉ nhận .xlsx, tối đa 5 MB, mỗi sheet tối đa 20.000 dòng. Tên sheet và cột theo mã trong đặc tả, không phân biệt hoa thường, thứ tự cột tùy ý.
  - Kiểm tra toàn bộ trước, rồi ghi nguyên khối: một lỗi thì không ghi gì. Lỗi ghi theo dạng "Dòng n, cột c: …", mỗi sheet hiển thị tối đa 30 lỗi.
  - Sheet có trong file **thay toàn bộ** bảng cùng tên, kể cả dòng nhập tay. Ngoại lệ: `khach_hang` chỉ thêm mới / cập nhật theo CIF, vì xóa khách sẽ xóa dây chuyền dữ liệu nhập tay.
  - CIF ở các sheet con phải có sẵn trong DB hoặc trong sheet khach_hang của cùng file.
  - `rm` chưa có tài khoản: cảnh báo, để trống người phụ trách. `rm` sai vai trò hoặc khác chi nhánh: chặn.
  - Định dạng số: "2,15", "1.234,5", "5.000.000", "1234.5". Ngày: yyyy-mm-dd, dd/mm/yyyy (kiểm tra chặt) hoặc số ngày serial của Excel.
  - Sheet ty_gia, duong_cong_gap, tham_so, chi_nhanh, nguoi_dung, lich_su_gap: báo "bỏ qua" kèm lý do.
- Nghĩa vụ hiển thị kèm "Nghĩa vụ A" tính bằng `pricing.domain.HedgePolicy` (UPAS cộng lãi).
- Thêm lớp cơ sở `shared.persistence.AuditedEntity` (cột audit và version) cho các entity nhập tay mới.

## Consequences
- Nạp lại sheet nghia_vu_tttm hay khoan_vay sẽ xóa các dòng nhập tay. UI cảnh báo trước và hộp thoại xác nhận ghi rõ số dòng sẽ bị thay.
- Chưa ghi nhật ký cho các lần bị từ chối truy cập (spec 3.4). Lý do: audit nằm trong transaction của request, nên bị rollback cùng lỗi. Cần cơ chế ghi riêng (REQUIRES_NEW) ở giai đoạn sau.
- Chưa gắn tài khoản KH với CIF; để GĐ6 (cổng khách hàng).

## Amendment 2026-11-27 (user requirement)
- Mỗi bảng có màn nhập tay thì nạp Excel ngay trên màn đó ("Cách 2"):
  - Màn Khách hàng: khach_hang, nghia_vu_tttm, khoan_vay. Chỉ Trụ sở chính được nạp, vì sheet con thay dữ liệu của mọi chi nhánh.
  - Màn Ngày nghỉ: ngay_nghi.
- Màn "Nạp dữ liệu" chỉ còn các bảng nạp bằng Excel. Sheet gửi nhầm màn được báo "bỏ qua" kèm tên màn đúng.
- Cài đặt: enum `dataimport.dto.ImportScope` (SOURCE_DATA, CUSTOMERS, HOLIDAYS), mỗi phạm vi có bộ endpoint và quyền riêng.
- Dữ liệu mẫu giả lập trong `docs/samples/` gồm 5 khách hàng và các chứng từ ví dụ của đặc tả.
