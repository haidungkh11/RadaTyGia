# HANDOFF — Radar Tỷ Giá / Điểm Tựa XNK (snapshot 2026-11-27)

> Ngữ cảnh độc lập cho agent ở phiên tiếp theo. Thứ tự đọc: `CLAUDE.md` (nguồn quy tắc chính, có "Requirement change log"), file này, `docs/ROADMAP-DIEM-TUA-XNK.md`, ADR `docs/adr/0008`, `0009`, rồi `.claude/rules/*` liên quan.
> Người dùng giao tiếp bằng **tiếng Việt**; UI tiếng Việt. Người dùng thường chọn phương án "(Recommended)", nhưng muốn được hỏi khi nghiệp vụ còn mơ hồ.

## 1. Trạng thái tức thời (đã kiểm tra lúc viết)
- **Không có việc làm dở.** Việc cuối cùng đã xong và đã test: thêm Nạp Excel cho màn Chi nhánh và nạp 31 chi nhánh tạm.
- **Test lần chạy cuối:**
  - Backend `./mvnw verify`: **65/65 pass** (cần Docker).
  - Frontend `npm run lint` pass; `ng test` **62/62 pass** (17 file); `npm run build` pass.
- **Git:** nhánh `master`, **chưa có commit nào**, mọi file đều untracked. Người dùng chưa yêu cầu commit.
- **Dịch vụ local đang chạy** (do agent khởi động; sẽ tắt khi phiên đóng):
  - Postgres Docker `radar-ty-gia-postgres-1` ở 127.0.0.1:5433.
  - Backend :8090 (`SPRING_PROFILES_ACTIVE=local ./mvnw -o spring-boot:run`).
  - `ng serve` :4200.
- **DB local** (Flyway đã ở **V8**):
  - Users: `admin` (TSC_NHAP, mật khẩu `1`), `khdemo` (KH, `password-123`), `rm01` / `rm02` (RM, chi nhánh CN001, mật khẩu `Demo@2026`).
  - 32 chi nhánh: CN001 "CN Hoàn Kiếm (giả lập)" và 31 chi nhánh `TAM-*`.
  - 5 khách (KH-0215…0219), 3 nghĩa vụ (IL-26-0412 UPAS, ELC-26-0091A, DP-26-0077 EUR), 1 khoản vay (KV-26-0107).
  - 12 ngày nghỉ VN năm 2027; 0 tỷ giá niêm yết.
  - Dữ liệu có từ trước: 4 cost_price, 2 phiên gap. **Không xóa dữ liệu người dùng.**
- **Docker Desktop:** engine có thể "treo" (lỗi 500, log `no route to host 192.168.65.7`). Cách sửa: người dùng Quit Docker Desktop → `wsl --shutdown` → mở lại. Agent không được tự kill tiến trình Docker. Agent dừng được tiến trình do chính mình khởi động, hoặc khi người dùng yêu cầu rõ.

## 2. Sản phẩm và nguồn yêu cầu
- Web nội bộ (có đăng nhập) phục vụ kinh doanh ngoại tệ cho doanh nghiệp XNK.
- **Nguồn nghiệp vụ:** đặc tả "Điểm Tựa XNK" v1.14 (`Dac_ta_nghiep_vu_va_chuc_nang_Diem_Tua_XNK (1).docx`, thư mục gốc), làm theo giai đoạn: `docs/ROADMAP-DIEM-TUA-XNK.md`.
- **Lệch có chủ đích so với đặc tả (người dùng chốt):**
  - **Giữ nguyên** Bảng giá vốn và Đường cong gap USD: không trình/duyệt hai người, không gộp USD+EUR, không có đường cong EUR.
  - Khoản EUR không định giá, hiển thị "chuyển Treasury báo giá".
  - Không đổi tên sản phẩm, không làm tab "Lịch sử tỷ giá", không khóa đăng nhập sau 5 lần sai, không làm tool MCP / Genie Codie.
- **Không bịa dữ liệu.** Dữ liệu giả lập chỉ vào hệ thống qua nhập tay hoặc file mẫu, có ghi "(giả lập)". Dữ liệu thật (chi nhánh, ngày lễ) phải có nguồn, không điền theo trí nhớ.

## 3. Công nghệ và kiến trúc
- **Backend:** Java 17 (`JAVA_HOME="/c/Program Files/Java/jdk-17"`; `java` mặc định của máy là bản 11), Spring Boot 4.1.3, Maven wrapper (chạy `-o` offline), Flyway, JPA (`ddl-auto=validate`), JWT HS256, springdoc, Apache POI 5.5.1, Testcontainers `postgres:18.1-alpine`.
- **Frontend:** Angular 21 standalone/zoneless/OnPush/signals, Vitest (`maxWorkers: 2`), giao diện Berry (Bootstrap 5.3.8, Tabler icons), Chart.js 4.6.2.
- **Modular monolith** `vn.radartygia.<module>`. Mỗi module có `entity/ dto/ repository/ service/(interface) service/impl/ controller/`.
  - Công thức thuần đặt ở `<module>.domain`.
  - Entity nhập tay mới kế thừa `shared.persistence.AuditedEntity`.

## 4. Chức năng đã hoàn thành (đều có test)
| Nhóm | Nội dung chính | File / ADR |
|---|---|---|
| Đăng nhập, người dùng, phân quyền, nhật ký, hồ sơ | JWT access trong bộ nhớ + refresh cookie xoay vòng; ma trận quyền đọc từ DB mỗi request | ADR-0003/0004 |
| Bảng giá vốn | CRUD, xóa nhiều dòng | ADR-0005, `costprice` |
| Đường cong gap USD | 10 kỳ hạn, phiên bất biến, nạp file, lịch sử | ADR-0006, `gapcurve` |
| Dashboard | 2 biểu đồ theo ngày | ADR-0007 |
| **5 vai trò + chi nhánh (GĐ1a)** | TSC_NHAP, TSC_DUYET (cả hai toàn quyền, không chỉnh), RM, LD_CN (bắt buộc có chi nhánh đang hoạt động), KH; V7 chuyển TSC→TSC_NHAP, CN→RM; màn `/admin/branches` | ADR-0008, `branch`, `user` |
| **Bộ tính kỳ hạn (GĐ1b)** | `pricing.domain`: `BusinessCalendar`, `ForwardPricing`, `HedgePolicy`, `RateComparison`, `Side`, `CurvePoint`, `PricingException`. Test bằng ví dụ đặc tả: `PricingSpecExamplesTest` (16) — **giữ nguyên các vector này** | ADR-0008 |
| **Dữ liệu nguồn (GĐ1c)** | V8; module `customer` (khách, nghĩa vụ TTTM, khoản vay nhập tay; nhu cầu, giao dịch, lịch sử FX, chính sách chỉ đọc), `refdata` (ngày nghỉ CRUD, giá niêm yết chỉ đọc), `dataimport` | ADR-0009 |
| **Nạp Excel theo màn** | `ImportScope`: SOURCE_DATA → `/data-import`; CUSTOMERS → `/customers/import` (chỉ head office); HOLIDAYS → `/holidays/import`; BRANCHES → `/branches/import` (upsert theo mã, không xóa). Mỗi phạm vi có `/validate`, `/template`. UI dùng chung `ExcelImportDialog`, `ImportReportView` | `dataimport/*`, `features/data-import/*` |
| Tỷ giá niêm yết | Chỉ nạp Excel, không có màn. "Dữ liệu đang dùng" hiện khoảng ngày (`TableStatus.fromDate/toDate`) | CLAUDE.md |

**Màn hình:** `/dashboard`, `/cost-prices`, `/gap-curve[/history[/:id]]`, `/customers`, `/customers/:id`, `/data-import`, `/admin/{users,branches,holidays,permissions,audit}`, `/profile`.

## 5. Quy tắc nghiệp vụ quan trọng
- **Phạm vi dữ liệu:** head office thấy mọi chi nhánh; RM/LD_CN chỉ chi nhánh mình (403 `CUSTOMER_OUT_OF_BRANCH`); vai trò khác bị từ chối. Người phụ trách chính phải là RM đang hoạt động cùng chi nhánh (`INVALID_PRIMARY_RM`) và không giới hạn quyền.
- **Quyền:** `DASHBOARD_VIEW, COST_PRICE_VIEW/MANAGE, GAP_CURVE_VIEW/MANAGE, USER_*, BRANCH_MANAGE, REFERENCE_DATA_MANAGE, CUSTOMER_VIEW, CUSTOMER_MANAGE, DATA_IMPORT, AUDIT_VIEW, ROLE_PERMISSION_MANAGE` (không cấp được cho vai trò ngoài head office).
  - Mặc định trên DB local: RM = LD_CN = DASHBOARD_VIEW, GAP_CURVE_VIEW, CUSTOMER_VIEW (người dùng đã bỏ COST_PRICE_VIEW của CN từ trước); KH = DASHBOARD_VIEW.
- **Nạp Excel:**
  - Chỉ .xlsx ≤ 5 MB, ≤ 20 000 dòng mỗi sheet, mã sheet/cột theo đặc tả.
  - Kiểm tra toàn bộ rồi ghi nguyên khối; lỗi ghi "Dòng n, cột c: …", tối đa 30 lỗi mỗi sheet.
  - Sheet có trong file thay toàn bộ bảng, trừ `khach_hang` và `chi_nhanh` (upsert, không xóa).
  - Số nhận dạng "2,15", "1.234,5", "5.000.000"; ngày yyyy-mm-dd, dd/mm/yyyy (kiểm chặt) hoặc serial Excel.
  - Sheet gửi nhầm màn được báo "Bỏ qua: nạp ở màn X".
- **Công thức (đặc tả 6–9):**
  - Ngày giao ngay = ngày dữ liệu + 2 ngày làm việc (bỏ T7, CN, ngày nghỉ VN + US); d = số ngày lịch.
  - Gap nội suy tuyến tính; d > 365 → "chuyển Treasury". Khách mua dùng spot bán + gap bán + NIM; khách bán dùng spot mua + gap mua − NIM.
  - Điểm = spot × gap/100 × d/365; giá vốn = làm tròn HALF_UP 0 lẻ.
  - UPAS: số tiền × (1 + lãi × ngày/360). Chính sách 90/60/30% cho ≤30/≤90/≤180 ngày.
  - S₀ = nhập tay, nếu không thì tỷ giá niêm yết đúng ngày hoặc phiên gần nhất trước đó (khách mua lấy NH bán, khách bán lấy NH mua). Ngưỡng nhận định 0,2%.
  - Trần NIM = floor(khoảng cách) và floor(khoảng cách − S₀ × x%). NIM < 0 bị chặn; ngoài 10–40 hoặc vượt trần thì cảnh báo.

## 6. Dữ liệu thật đã nạp (DB local) và nguồn
- **Chi nhánh `TAM-*`:** 31 chi nhánh lấy từ PDF chính thức "phòng giao dịch mở cửa cuối tuần" (vietinbank.vn, 12/2024). **Mã do đội tự đặt**; danh sách thiếu (VietinBank có ~157 chi nhánh). File `docs/samples/chi_nhanh_tam_tu_pdf_cuoi_tuan.xlsx`.
  - Khi có danh sách chính thức: nạp ở màn Chi nhánh, rồi chuyển `TAM-*` sang `ngung`.
- **Ngày nghỉ VN 2027** (Thông báo 11483/TB-BNV ngày 09/10/2026 + Báo Chính phủ): 01/01; 04, 05, 08, 09, 10/02; 16/04; 30/04; 03/05; 02, 03/09; 24/11.
  - Chưa thêm 27/7: luật đã thông qua 21/11/2026 nhưng chưa có lịch nghỉ cụ thể.
  - Năm 2026 không có nguồn chính thức.
- **Ngày nghỉ US 2027** (nạp 27/11/2026 qua API, nguồn federalreserve.gov K.8, cập nhật 08/07/2026): 9 ngày Reserve Banks đóng cửa trong tuần: 01/01, 18/01, 15/02, 31/05, 05/07 (bù cho 04/07 rơi vào CN), 06/09, 11/10, 11/11, 25/11. Hai ngày rơi vào T7 (19/06, 25/12) không cần thêm vì Reserve Banks vẫn mở ngày T6 liền trước.
- **Dữ liệu mẫu giả lập:** `docs/samples/mau_khach_hang_gia_lap.xlsx`. Hạn mức và phân khúc tự đặt, có ghi "giả lập".

## 7. Lỗi đã gặp và lưu ý môi trường
- **Heredoc trong Bash tool** hay lỗi "unexpected EOF" khi nội dung có nhiều dấu nháy. Viết file bằng Write, hoặc viết script Python vào scratchpad rồi chạy `python -I script.py`.
- **Python `-I`** bỏ qua `PYTHONIOENCODING`: dùng `sys.stdout.reconfigure(encoding='utf-8')`. Gọi API tiếng Việt bằng Python urllib (không dùng curl hay PowerShell).
- **Java single-file chứa tiếng Việt:** chạy với `-Dfile.encoding=UTF-8`, nếu không chữ sẽ bị lỗi font (`KhÃ´ng`).
- **Máy không có openpyxl / pypdf.**
  - Tạo xlsx: chạy Java single-file với các jar POI trong `~/.m2` (lệnh mẫu trong lịch sử: poi, poi-ooxml, poi-ooxml-lite 5.5.1, xmlbeans 5.3.0, commons-compress 1.28.0, commons-io 2.22.0, commons-collections4 4.5.0, log4j-api 2.25.5, commons-math3 3.6.1, SparseBitSet 1.3, commons-lang3 3.20.0, commons-codec 1.21.0).
  - Đọc PDF: `pdftotext` (`/mingw64/bin`).
  - `mvnw dependency:*` không chạy được offline.
- **Chạy lại backend:** `spring-boot:run` tách JVM con. Sau khi `TaskStop` cần dừng thêm PID đang LISTEN ở 8090.
- **Vitest:** chạy từ đường dẫn `D:\` (chữ D hoa, qua PowerShell). Không chạy lint, test, build song song.
- **Chụp màn hình:** script CDP `scratchpad/shots/shoot*.mjs` (Chrome headless `C:\Program Files (x86)\Google\Chrome\Application\chrome.exe`, Node 22 WebSocket). Scratchpad có thể đã bị xóa; nếu cần thì viết lại.
- **Lỗi đã sửa:**
  - `31/02/2026` từng được chấp nhận: đã chuyển sang `ResolverStyle.STRICT`.
  - Test cũ đổi vai trò sang `CN`: đã sửa thành RM kèm chi nhánh.
- **Lỗi còn tồn tại:** không có lỗi đã biết.

## 8. Vấn đề còn mở
- Chưa có danh sách chính thức đủ ~157 chi nhánh (chờ người dùng cung cấp file nội bộ).
- Ngày nghỉ US mới có năm 2027; năm 2028 trở đi phải nạp thêm (trang K.8 của Fed đã có lịch đến 2030).
- GĐ2 đã chốt (27/11/2026, xem CLAUDE.md "GĐ2 scope decisions"): làm forward trước, CCS sau; GĐ2 chỉ tính, chưa lưu; `PRICING_USE` cấp cho RM + LD_CN; phiên gap cũ thì vẫn tính nhưng cảnh báo; hạn mức phái sinh so sánh thẳng.
- Chưa ghi nhật ký cho các lần bị từ chối truy cập (cần audit REQUIRES_NEW).
- Chưa gắn tài khoản KH với CIF (để GĐ6).
- Bảo mật còn thiếu: rate limit, xác thực email, quên mật khẩu, MFA.
- Gap curve: ngưỡng 30 bp và công thức tuyến tính chưa được treasury xác nhận.
- Chưa commit git lần nào.

## 9. Bước tiếp theo (GĐ2 — bàn định giá kỳ hạn, đặc tả 6, 8.1, 9, 16.2)
Bắt đầu bằng việc hỏi người dùng có muốn thêm ngày nghỉ US 2027 (theo lịch Fed, có nguồn) trước không. Sau đó:
1. **Backend: module `pricing`** (service, controller, dto), API ví dụ `POST /api/v1/pricing/forward/quote` với input `{obligationId, amount, valueDate, nimVnd, keepBenefitPct}`. Logic:
   - Lấy phiên gap USD đang hiệu lực (`GapCurveService`: spot mua/bán + 10 kỳ hạn) và ngày nghỉ (`ReferenceDataService.holidayDates()`).
   - S₀ từ `trade_obligation.issue_rate`, nếu không có thì `ReferenceDataService.listedRates()`.
   - Phần đã phòng ngừa h = tổng `fx_deal` FORWARD cùng chiều có `obligation_ref` = mã khoản.
   - Chính sách: `hedge_policy`, mặc định 30/60/90.
   - Trả về giá vốn, giá chào, cách tính, so sánh + **nguồn S₀** (niêm yết ngày nào / nhập tay / chưa có), trần NIM, mức NIM, kịch bản, 5 kiểm soát (≤ phần còn mở, ≤ hạn mức phái sinh, NIM ≥ 0, NIM trong biên, có chứng từ).
   - EUR → `UNSUPPORTED` "chuyển Treasury". Phạm vi theo chi nhánh như module `customer`. Thêm quyền mới (ví dụ `PRICING_USE`) kèm migration V9 cấp mặc định cho RM.
2. **Frontend:** màn bàn định giá, mở từ hồ sơ khách (nút ở mỗi nghĩa vụ). Hiển thị theo đặc tả 16.2; giá trị luôn là chuỗi thập phân.
3. **Kiểm thử:** dùng dữ liệu mẫu IL-26-0412. Kỳ vọng ngày dữ liệu 19/11/2026 → d = 22, giá vốn 25.788, NIM 25 → giá chào 25.813, S₀ 26.154 → lợi ích 244.548.150. Phiên gap đang có trên DB local có thể khác dữ liệu đặc tả, nên test tích hợp tự dựng phiên gap riêng.
4. Đọc trước: `pricing/domain/*`, `gapcurve/service/GapCurveService.java`, `customer/service/impl/CustomerServiceImpl.java` (mẫu phân quyền theo chi nhánh), `refdata/service/ReferenceDataService.java`, `features/customers/customer-detail.page.*`.
5. Mỗi thay đổi phải: chạy backend verify, rồi frontend lint/test/build (lần lượt), chụp màn hình; cập nhật CLAUDE.md (change log) và rules/ADR (ADR-0010 cho GĐ2); báo cáo tiếng Việt.
