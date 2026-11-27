# Lộ trình triển khai đặc tả "Điểm Tựa XNK" v1.14

Nguồn: `Dac_ta_nghiep_vu_va_chuc_nang_Diem_Tua_XNK (1).docx` (gốc). Quyết định: ADR-0008. Cập nhật: 2026-11-26.

## Phạm vi giữ nguyên (người dùng chốt 2026-11-26)
- **Bảng giá vốn** (`/cost-prices`) và **Đường cong gap lãi suất USD** (`/gap-curve`): giữ nguyên như hiện tại.
  - Không thêm trình/duyệt hai người.
  - Không gộp thành bảng giá USD+EUR.
  - Không thêm đường cong EUR.
- **EUR**: chưa định giá forward; hiển thị "Ngoại tệ khác — chuyển Treasury báo giá".
- Không đổi tên sản phẩm, không thêm lại tab "Lịch sử tỷ giá", chưa làm khóa đăng nhập sau 5 lần sai.
- Không làm tool MCP / Genie Codie (thuộc nền tảng cuộc thi).

## Giai đoạn
| GĐ | Nội dung | Mục đặc tả | Trạng thái |
|---|---|---|---|
| 1a | 5 vai trò, danh mục chi nhánh, gán chi nhánh cho RM / LĐ CN | 2, 3.1–3.4 | **Xong** (2026-11-26) |
| 1b | Bộ tính: ngày giao ngay, nội suy gap, giá vốn / giá chào, nghĩa vụ và phần thiếu theo chính sách, S₀, nhận định, trần NIM, mức NIM, kịch bản | 6, 7, 8.1, 9 | **Xong**, ở mức domain có test (2026-11-26) |
| 1c | Dữ liệu nguồn: khách hàng, nghĩa vụ TTTM, nhu cầu dự kiến, khoản vay, giao dịch, lịch sử FX, chính sách, giá niêm yết, ngày nghỉ; nạp Excel nguyên khối + file mẫu (ADR-0009). Gắn CIF cho tài khoản KH và tham số dời sang GĐ6 | 4, 15.2 | **Xong**; integration test chưa chạy được (Docker lỗi) |
| 2a | Bàn định giá forward cho nghĩa vụ TTTM (API + màn hình, hiện nguồn S₀: niêm yết ngày nào / nhập tay / chưa có), 5 kiểm soát. Chỉ tính, chưa lưu (lưu/gửi báo giá ở GĐ4). Quyền `PRICING_USE` cho RM + LĐ CN. Phiên gap cũ hơn hôm nay: vẫn tính, cảnh báo rõ | 6, 7, 8.1, 9, 16.2 | Đang làm (chốt 2026-11-27) |
| 2b | Định giá CCS cho khoản vay | 8.2, 10, 16.3, PL A | Sau khi duyệt 2a |
| 3 | Radar "Việc hôm nay" (G1–G4, T1, R0–R8), danh sách / hồ sơ khách; khoản dự kiến DK-… (trừ chứng từ thật, 7.1) và định giá chúng trên bàn định giá | 7.1, 11, 16.1, 16.6 | |
| 4 | Báo giá BC-…, bản chào sửa được, vòng đời, STALE khi có phiên gap mới, giao dịch giả lập | 16.4–16.5, 18 | |
| 5 | Bản tin (HTML sandbox, duyệt hai người), khuyến nghị TSC (R9, đảo chiều, chấm điểm), gợi ý chủ động | 12, 15.3–15.4 | |
| 6 | Màn tham số có duyệt; cổng khách hàng (5 màn, P11–P13) | 8.3, 15.6, 17 | |

## Nhập tay hay chỉ nạp Excel (agent đánh giá, người dùng giao 2026-11-26)
Mọi bảng đều nạp được bằng Excel nguyên khối (một lỗi thì không nạp gì) và có file mẫu. Từ 27/11/2026, bảng nào có màn nhập tay thì nạp Excel ngay trên màn đó: khách hàng, nghĩa vụ, khoản vay ở màn Khách hàng; ngày nghỉ ở màn Ngày nghỉ. Màn Nạp dữ liệu chỉ còn các bảng nạp bằng Excel.

| Bảng | Màn nhập tay | Lý do |
|---|---|---|
| chi_nhanh | Có (xong) | Ít dòng, sửa lẻ thường xuyên, cần ngay để gán RM |
| khach_hang | Có (xong) | Thông tin cốt lõi; hạn mức và RM phụ trách thay đổi lẻ tẻ |
| nghia_vu_tttm | Có (xong) | Phát sinh từng chứng từ (L/C, UPAS…); RM / TSC cần thêm khi có chứng từ mới |
| khoan_vay | Có (xong) | Ít dòng, nguồn cho R7 / R8 và CCS |
| ngay_nghi | Có (xong) | Ít dòng, ảnh hưởng trực tiếp ngày giao ngay |
| tham_so | Có (GĐ6, có duyệt) | Đặc tả 15.6; trước đó dùng giá trị mặc định mục 20 |
| nhu_cau_du_kien | Excel | Nhiều kỳ, khai báo định kỳ |
| giao_dich | Excel (+ tự sinh khi khách đồng ý, GĐ4) | Nguồn Treasury |
| lich_su_fx | Excel | Số liệu tổng hợp hằng tháng từ kho dữ liệu |
| chinh_sach | Excel | Ít khi đổi; mặc định 30/60/90 |
| lich_su_ty_gia (+ _eur) | Excel, không có màn (chốt 27/11/2026) | Chuỗi ngày dài, chỉ dùng tra S₀. Màn Nạp dữ liệu hiện khoảng ngày đang có; bàn định giá GĐ2 ghi rõ nguồn S₀ |

## Ghi chú về các tính toán đã khớp đặc tả (test `PricingSpecExamplesTest`)
- 19/11/2026 → ngày giao ngay 23/11/2026; d = 22 (15/12) và 42 (04/01/2027).
- IL-26-0412: gap(22) = 2,14639%, điểm 33,3, giá vốn 25.788, giá chào 25.813, NIM 0,097% giá trị, tổng chênh 0,225%.
- ELC-26-0091A: điểm 52,7, giá vốn 25.798, giá chào 25.773.
- Nghĩa vụ UPAS 1.024.500; phần thiếu 717.150.
- Lợi ích so với S₀ 244.548.150 (1,30%); trần NIM 366 / 235; bảng kịch bản 9.3 khớp từng dòng.
- Chưa làm: CCS (mục 10, phụ lục A), sẽ làm ở GĐ2.
