# Radar Tỷ Giá — Project Instructions

## Product context
Radar Tỷ Giá is a public-facing web application for monitoring foreign-exchange rates from external data providers. Its initial capabilities are:
- Dashboard for latest rates and freshness (behind login, see Roles section).
- Bảng giá vốn (cost price table).
- Đường cong gap lãi suất (USD/VND interest-rate gap curve).
- Admin console for users, providers, ingestion health, and system configuration.

The product is informational. It does not execute FX trades, payments, or transfers and must not present indicative data as an executable quote.

**Business specification (2026-11-26):** the user's spec "Điểm Tựa XNK" v1.14 (`Dac_ta_nghiep_vu_va_chuc_nang_Diem_Tua_XNK (1).docx`, repo root) is the source for the remaining features (forward pricing, radar, quotes, bulletins, recommendations, customer portal). It is implemented in phases: see `docs/ROADMAP-DIEM-TUA-XNK.md` and ADR-0008. Confirmed deviations from the spec: the existing Bảng giá vốn and Đường cong gap (USD) stay **unchanged** (no maker-checker, no USD+EUR price set, no EUR curve); EUR exposures are not priced ("chuyển Treasury báo giá"); no product rename, no "Lịch sử tỷ giá" tab, no 5-attempt login lockout, no Genie Codie/MCP tools. Simulated data enters only through user entry or Excel import; the app never generates figures.

## Confirmed technology and deployment
- Frontend: Angular + TypeScript.
- Backend: Java + Spring Boot.
- Database: PostgreSQL.
- Local/initial deployment: Docker Compose.
- Architecture: modular monolith, with provider integrations isolated behind adapters.
- Repository layout:
  - `frontend/` — Angular application.
  - `backend/` — Spring Boot application.
  - `database/` — versioned migrations and database documentation.
  - `infra/docker/` — Dockerfiles, Compose files, and container configuration.
  - `docs/` — product, architecture, API, security, operations, and ADRs.

Use versions already selected in the repository. If none exist, recommend compatible supported versions and ask before pinning major versions.

## Selected versions (confirmed 2026-11-25, see ADR-0002)
| Area | Version / choice |
|---|---|
| Java | 17 (JDK at `C:\Program Files\Java\jdk-17`; machine default `java` is 11 — always set `JAVA_HOME` to JDK 17) |
| Spring Boot | 4.1.3, Maven via wrapper (`backend/mvnw`), Maven 3.10.1 |
| Base package | `vn.radartygia` (artifact `radar-ty-gia`) |
| Angular | 21.2.x, standalone, zoneless, Vitest unit tests, angular-eslint |
| UI theme | Berry Free Angular Admin (MIT, CodedThemes) SCSS on Bootstrap 5.3.8, Tabler Icons, self-hosted Roboto (`@fontsource/roboto` 5.3.0); no ng-bootstrap |
| Node / npm | 22.12 / 11.7 |
| PostgreSQL | `postgres:18.1-alpine` (Compose and Testcontainers must use the same tag) |
| Migrations | Flyway, `backend/src/main/resources/db/migration`, `ddl-auto=validate` |
| Excel | Apache POI `poi-ooxml` 5.5.1 (gap curve import/template) |
| Charts | Chart.js 4.6.2 (MIT, pinned exact, lazy-loaded via `shared/ui/LineChart`). **Not ApexCharts ≥ 4** (dual licence, paid for orgs ≥ USD 2M) |
| Runtime images | `eclipse-temurin:17.0.17_10-jre-alpine`, `nginxinc/nginx-unprivileged:1.28.0-alpine` |

Spring Boot 3.5 was originally chosen but is out of OSS support; the user approved 4.1.3 instead. Upgrades of any major/minor version require user approval.

## Current code layout and base conventions
- Backend modules are packages under `vn.radartygia` (`rates`, `providers`, `ingestion`, `identity`, `user`, `permission`, `audit`, `branch`, `customer`, `refdata`, `dataimport`, `costprice`, `gapcurve`, `pricing`, `admin`, `system`), each with a `package-info.java` stating its responsibility. Cross-cutting code lives in `shared` (`shared.web`, `shared.config`).
- **Standard module structure** (required by the user, reference implementation: `user`): `entity/` (JPA), `dto/` (records: requests with Bean Validation, responses with `from(entity)`), `repository/` (Spring Data), `service/` (**interface**), `service/impl/` (`*ServiceImpl`, `@Transactional`), `controller/` (thin, `@Tag`/`@Operation` for Swagger). Controllers depend on the service interface, never on the impl or repository.
- Business errors: throw `shared.web.ApiException(status, CODE, safe Vietnamese message)`. Paginated lists return `shared.web.PageResponse` (size capped at 100).
- Swagger UI: `/swagger-ui.html`, OpenAPI JSON `/v3/api-docs` (springdoc 3.1.1). Toggle with `APP_API_DOCS_ENABLED` (Compose default false; not proxied by nginx). Sample public API: `GET /api/v1/info` → `{"name":"Radar Tỷ Giá"}` (`system.InfoController`, name from `app.info.name`).
- Errors: `shared/web/GlobalExceptionHandler` returns RFC 9457 Problem Details with stable `code` (`ErrorCodes`) and `correlationId`. Add new codes to `ErrorCodes`; never put exception messages in responses.
- Correlation: `CorrelationIdFilter` reads/generates `X-Request-Id`, puts it in MDC key `correlationId`; the Angular `correlationIdInterceptor` sends one on every request.
- Time: inject the `Clock` bean (UTC) instead of calling `Instant.now()`.
- Entity audit columns: annotate with `@EntityListeners(AuditingEntityListener.class)` + `@CreatedDate/@CreatedBy/@LastModifiedDate/@LastModifiedBy` (`shared.config.JpaAuditingConfig` supplies the Clock time and the authenticated username, `system` otherwise).
- Write conflicts (`DataIntegrityViolationException`, optimistic locking) map to 409 `DATA_CONFLICT`.
- CORS: exact origins via `app.cors.allowed-origins` (`APP_CORS_ALLOWED_ORIGINS`); wildcards fail at startup. Default deployment is same-origin through nginx, so CORS is off.
- Actuator: only `health` exposed, no details; nginx exposes only `/actuator/health` publicly.
- Frontend: `src/app/core` (API base URL token `API_BASE_URL` = `/api/v1`, HTTP interceptors, `toApiError`), `src/app/shared` (`DecimalString` branded type — rates stay strings), `src/app/features/<feature>/<feature>.page.ts` lazy-loaded routes. UI text is Vietnamese; `<html lang="vi">`.
- **UI look & feel (required, 2026-11-25): Berry dashboard style** (https://berrydashboard.com/angular/free/default), colors preset-1: primary `#2196f3`, secondary `#673ab7`, light body `#e3f2fd`/`#eef2f6`. Theme SCSS lives in `frontend/src/scss/` (upstream copy, see its README/LICENSE; do not edit, put overrides in `src/styles.scss`). `<body part="preset-1">` is required for the preset colors.
  - Authenticated pages render inside `core/layout/AdminLayout` (Berry `pc-sidebar` + `pc-header` + `pc-container` + footer); menu config in `core/layout/navigation.ts` (groups/items with optional `roles`).
  - Login/register use `features/auth/AuthShell` (split screen: gradient brand panel + Berry card form with `form-floating` inputs, `btn-secondary`).
  - Build pages from Berry/Bootstrap classes (`card`, `earning-card bg-secondary-dark/bg-primary-dark`, `total-income-card`, `bg-light-*`, `avatar`, `ti ti-*` icons). Logo: `shared/BrandLogo` (own radar mark; never use Berry/CodedThemes branding, logos, demo data, promo links, or their tracking script).
  - Admin screens: `features/admin/{users,permissions,audit}`, profile `features/profile`; shared UI in `shared/ui` (`Modal` on native `<dialog>`, `ToastService`/`ToastContainer`, `Pagination`, `RoleBadge`/`StatusBadge`). Routes `/admin/users`, `/admin/permissions`, `/admin/audit`, `/profile`.
  - Dashboard widgets show only real data; when there is no data, show an explicit empty state (never sample numbers/charts).
- Dev proxy: `frontend/proxy.conf.json` forwards `/api` and `/actuator` to `localhost:8090` (local backend port; 8080 is taken by another service on the dev machine). In Docker the backend still listens on 8080 internally.

## Roles, authentication and access model (confirmed 2026-11-25, ADR-0003)
- Roles (single role per user, `user.entity.Role`, ADR-0008, confirmed 2026-11-26): **TSC_NHAP** = TSC nhập (maker) and **TSC_DUYET** = TSC duyệt (checker) — both head office (`isHeadOffice()`), both implicitly hold **all** permissions incl. user/permission admin; **RM** = cán bộ KDNT chi nhánh; **LD_CN** = lãnh đạo chi nhánh (view only); **KH** = khách hàng doanh nghiệp. Spring authorities `ROLE_<role>`. RM/LD_CN must have an active branch (`app_user.branch_id`, `BRANCH_REQUIRED`/`BRANCH_INACTIVE`); other roles never keep one. Maker-checker is checked per approval operation (approver ≠ maker), not by role. V7 migrated TSC → TSC_NHAP, CN → RM (LD_CN got RM's grants).
- Branches (chi nhánh, module `branch`, screen `/admin/branches`, permission `BRANCH_MANAGE`): code = ma_cn (upper case, unique), name, region BAC/TRUNG/NAM, status ACTIVE/INACTIVE; deactivate, never delete. API `GET /api/v1/branches[/{id}]` (BRANCH_MANAGE or USER_VIEW), `POST`, `PUT /{id}` with version (BRANCH_MANAGE).
- The app requires login: the frontend opens on the login screen; right after a successful login the user is **always** redirected to `/dashboard` (no `returnUrl` back to the previously requested page; `authGuard` sends unauthenticated users to plain `/login`). All pages except `/login` and `/register` require authentication. (This supersedes the earlier "public anonymous dashboard" direction.)
- Self-registration (`POST /api/v1/auth/register`) always creates **KH**; any role in the request is ignored. Only users with USER_ROLE_ASSIGN change roles (`PATCH /api/v1/users/{id}/role` with `{role, branchId}`; head-office roles only by head office), and a user cannot change their own role. Role changes revoke the user's refresh tokens.
- Initial admin: created once at startup with role TSC_NHAP from `ADMIN_USERNAME`/`ADMIN_PASSWORD`/`ADMIN_EMAIL` (password 12-72 chars) if the account does not exist (`identity.bootstrap.AdminBootstrap`). Never hardcode credentials in committed files; never overwrite an existing account.
  - Local dev exception (user request): `app.bootstrap.admin.allow-weak-password: true` in the git-ignored `application-local.yml` lets the local admin use password `1` (login `admin` / `1`). Default is `false`; never enable it in `application.yml`, Compose, `.env.example`, or any shared/production environment. Because bootstrap never overwrites, changing the local admin password requires deleting the local `admin` row first.
- Auth is JWT: HS256 access token (15 min, claims `sub`=username, `role`, `uid`), signed with `APP_JWT_SECRET` (≥ 32 bytes, app refuses to start otherwise). The access token is kept **only in memory** in Angular (never localStorage). Refresh token: opaque random 256-bit, stored as SHA-256 hash in `refresh_token`, sent as `rtg_refresh` cookie (HttpOnly, Secure, SameSite=Strict, Path=/api/v1/auth, 7 days), rotated on every refresh; reuse of a rotated token revokes all of the user's tokens.
- **Permissions (ADR-0004, confirmed 2026-11-25):** authorization is by permission, not by role name. Codes in `permission.entity.Permission`: `DASHBOARD_VIEW, COST_PRICE_VIEW, COST_PRICE_MANAGE, GAP_CURVE_VIEW, GAP_CURVE_MANAGE, USER_VIEW, USER_CREATE, USER_UPDATE, USER_ROLE_ASSIGN, USER_LOCK, USER_PASSWORD_RESET, BRANCH_MANAGE, REFERENCE_DATA_MANAGE, CUSTOMER_VIEW, CUSTOMER_MANAGE, DATA_IMPORT, AUDIT_VIEW, ROLE_PERMISSION_MANAGE`.
  - TSC_NHAP/TSC_DUYET implicitly have **all** permissions and are not editable/stored. RM, LD_CN and KH grants live in table `role_permission` and are edited by head office on the "Phân quyền" screen. Defaults (after V8): RM = LD_CN = `DASHBOARD_VIEW, COST_PRICE_VIEW, GAP_CURVE_VIEW, CUSTOMER_VIEW`, KH = `DASHBOARD_VIEW`; user administration is head-office-only by default (user decision: branches do not manage users).
  - `ROLE_PERMISSION_MANAGE` is non-grantable (head office only). Hierarchy rules in `UserServiceImpl`: only head office may act on head-office accounts or assign/create head-office roles; nobody changes their own role or locks themselves; the last active head-office account (TSC_NHAP + TSC_DUYET counted together) can never be demoted or locked (`LAST_TSC`).
  - `AppJwtAuthenticationConverter` loads the user + permissions from the DB **on every request**: locking, role changes and matrix edits take effect immediately (locked users get 401). Authorities = `ROLE_<role>` + permission codes; secure endpoints with `@PreAuthorize("hasAuthority('<PERMISSION>')")`. New features must add a permission code (enum + defaults migration) instead of checking role names.
  - Login/refresh/`/users/me` return the user with `permissions[]`; the Angular menu, guards (`permissionGuard`) and buttons use `AuthService.can()` (UX only).
- Endpoints: public `GET /api/v1/info`, `POST /api/v1/auth/{register,login,refresh,logout}`; any signed-in user: `GET|PATCH /api/v1/users/me`, `POST /api/v1/users/me/password` (revokes all sessions); permission-protected: `GET /api/v1/users` (q/role/status/page/size/sort), `GET /api/v1/users/{id}`, `POST /api/v1/users`, `PATCH /api/v1/users/{id}`, `PATCH /api/v1/users/{id}/role`, `POST /api/v1/users/{id}/lock|unlock|reset-password`, `GET /api/v1/permissions`, `PUT /api/v1/permissions/roles/{RM|LD_CN|KH}`, `/api/v1/branches`, `GET /api/v1/audit-events`.
- **Bảng giá vốn (cost prices, ADR-0005, confirmed 2026-11-25):** module `costprice`, table `cost_price`, screen `/cost-prices` (sidebar "Bảng giá vốn" in group "Tỷ giá").
  - Fields: `baseCurrency` (ISO 4217 via `java.util.Currency`, not VND), `quoteCurrency` = always `VND` (price = VND per 1 unit of base), `dataDate` (DATE, calendar day), `bankBuyPrice`, `bankSellPrice` (NUMERIC(19,6), > 0, sell ≥ buy), `createdTime`, `createdBy`, `modifiedTime`, `modifiedBy` (Spring Data JPA auditing), `version` (optimistic locking).
  - Exactly one record per (currency, data date): duplicates → 409 `COST_PRICE_DUPLICATE`; update must send current `version`, else 409 `COST_PRICE_STALE`.
  - API: `GET /api/v1/cost-prices` (baseCurrency/from/to/page/size, newest date first), `GET /{id}`, `GET /currencies` (COST_PRICE_VIEW); `POST`, `PUT /{id}`, `DELETE /{id}`, `POST /bulk-delete {ids≤100}` (COST_PRICE_MANAGE). Delete is a **hard delete** recorded in the audit log with the deleted values.
  - Access: head office manages; RM/LD_CN view-only by default; KH no access.
  - UI: table with checkbox selection + "Xóa đã chọn", "Thêm giá vốn" button above the table, per-row "Cập nhật"/"Xóa"; prices entered as plain decimals with "." (grouping commas stripped), shown in vi-VN format via `formatDecimalVi`; dates shown via `formatIsoDateVi` (no time-zone shift).
- **Đường cong gap lãi suất (gap curve, ADR-0006, confirmed 2026-11-26):** module `gapcurve`, tables `gap_curve_version` + `gap_curve_point`, screens `/gap-curve`, `/gap-curve/history`, `/gap-curve/history/:id` (sidebar "Đường cong gap lãi suất" in group "Tỷ giá").
  - USD/VND only. Fixed 10 tenors (enum `Tenor`): ON 1, 1W 7, 2W 14, 3W 21, 1M 30, 2M 61, 3M 91, 6M 182, 9M 273, 1Y 365 days.
  - Per tenor and side (mua/bán): gap %/năm (NUMERIC(9,4), ≤ 4 decimals) and điểm VND (whole VND). The user enters one (basis GAP/POINT, stored); the other is derived: **điểm = spot × gap/100 × số ngày/365 → HALF_UP to 0 dp; gap = điểm × 365 × 100 / (spot × số ngày) → HALF_UP to 4 dp** (`GapMath`; frontend mirror `shared/decimal-math.ts` with BigInt — keep the shared test vectors identical). When a file row has both, gap wins.
  - Each session has data date + spot mua/bán (entered per session; prefilled from the USD/VND cost price of that date when available, `GET /gap-curves/spot-suggestion`, needs GAP_CURVE_MANAGE + COST_PRICE_VIEW).
  - Every "Cập nhật" creates a new immutable version (history kept); effective = latest by (data_date, id). Data date may not be earlier than the effective one; `basedOnVersionId` must equal the effective id (else 409 `GAP_CURVE_STALE`; publish is serialized with a Postgres advisory lock).
  - Δ vs previous session per side: change in %/năm, bp = change × 100, relative % (1 dp, null if previous 0); **|Δ| ≥ 30 bp is red**; zero shows "không đổi".
  - **Input methods (user requirement 2026-11-26): method 1 (primary) = direct entry in the on-screen table (date, spot, gap or points per cell); method 2 (secondary) = Excel/CSV import into the same draft.** The UI must present direct entry first; file import is a secondary/outline action, and imported values stay editable before "Cập nhật". Any new parameter table follows the same order.
  - Import (`POST /gap-curves/import`, multipart ≤ 1 MB, .xlsx sheets `ty_gia` + `duong_cong_gap`, or .csv with the same two sections, `;` or `,`, decimal "." or ",") only fills the on-screen draft; errors are returned per cell (`errors[].field` like `duong_cong_gap!C4`). Template: `GET /gap-curves/template` (.xlsx prefilled with the effective session + `huong_dan` sheet).
  - API: `GET /current`, `GET /` (history), `GET /{id}`, `GET /series?tenor&from&to` (GAP_CURVE_VIEW); `POST /`, `POST /import` (GAP_CURVE_MANAGE). Access: head office manages, RM/LD_CN view, KH none. Audit action `GAP_CURVE_UPDATED`.
- **Dashboard "Biến động theo ngày" (ADR-0007, confirmed 2026-11-26):** `features/dashboard/DailyCharts`, two stacked line charts on the **same calendar-day axis** (shared 7/30/90-day selector ending today, default 30; fixed y-axis width so days line up).
  - Top: cost price NH mua/bán of a selected currency (default USD, list from `GET /cost-prices/currencies`, COST_PRICE_VIEW); tooltip shows exact price and VND Δ vs the previous record (also before the range); no alert threshold for cost prices.
  - Bottom: USD/VND gap mua/bán %/năm of one selected tenor (default 1M) from `GET /gap-curves/series?tenor&from&to` (GAP_CURVE_VIEW, ≤ 366 days, last session per data date, server Δ vs previous data date); |Δ| ≥ 30 bp → red marker.
  - Each chart is shown only with its view permission (KH sees none by default). Days without data stay empty (no interpolation, no 0); no data → explicit empty state.
  - `plotValue()` in `daily-charts.model.ts` is the **only** allowed decimal-string → `number` conversion, for plotting pixel positions only; tooltips/labels use the original strings.
- Audit: `audit.service.AuditService.record(...)` writes `audit_event` in the caller's transaction for every user-admin, profile, password and permission change (actor, action, target, safe details, correlation ID; never secrets). Add an `AuditAction` for new sensitive operations.
- Login failures return one generic `INVALID_CREDENTIALS` message (no user enumeration on login). Registration returns `USERNAME_TAKEN`/`EMAIL_TAKEN`.
- Enforce authorization on the backend for every protected operation. Angular guards (`authGuard`, `guestGuard`, `roleGuard`) and role-filtered menus are UX only.
- **Customer source data (ADR-0009, GĐ1c, 2026-11-26):** modules `customer` (customers, trade obligations, loans with manual entry; forecast needs, deals, FX history, hedge policy read-only), `refdata` (holidays CRUD `/api/v1/holidays`, listed rates read-only for S₀), `dataimport` (one endpoint set per screen, `ImportScope`). Screens `/customers`, `/customers/:id`, `/data-import`, `/admin/holidays`.
  - **Import lives on the screen that owns the table (user requirement 2026-11-27):** tables with a manual-entry screen are imported there as "Cách 2 — Nạp Excel" (outline button, `ExcelImportDialog`): màn Khách hàng = `khach_hang` + `nghia_vu_tttm` + `khoan_vay` (`/api/v1/customers/import[/validate|/template]`, CUSTOMER_MANAGE and head office only — `IMPORT_HEAD_OFFICE_ONLY`), màn Ngày nghỉ = `ngay_nghi` (`/api/v1/holidays/import…`, REFERENCE_DATA_MANAGE), màn Chi nhánh = `chi_nhanh` (`ma_cn, ten_cn, trang_thai hoat_dong|ngung, khu_vuc`; upsert by code, never deletes; `/api/v1/branches/import…`, BRANCH_MANAGE). The "Nạp dữ liệu" screen (`/api/v1/data-import…`, DATA_IMPORT) keeps only Excel-only tables: nhu_cau_du_kien, giao_dich, lich_su_fx, chinh_sach, lich_su_ty_gia(_eur). A sheet sent to the wrong screen is reported as ignored with the screen to use. Any future table with its own screen follows the same rule.
  - Listed website rates (`lich_su_ty_gia`, `lich_su_ty_gia_eur`, user decision 2026-11-27): **Excel only, no screen** — they are not the cost price / gap curve but the published NH mua/bán per day, used only to look up S₀. The "Dữ liệu đang dùng" table shows their date range (`TableStatus.fromDate/toDate`); every place that shows S₀ must state its source (listed rate of which date, or manual) — implemented with the pricing desk in GĐ2. A screen is added only if single-day corrections become frequent.
  - Real reference data loaded locally (user request 2026-11-27): VN 2027 days off (12 weekdays per Thông báo 11483/TB-BNV 09/10/2026 + Báo Chính phủ; 27/7 left out until a dated day off is announced; US 2027 = 9 weekday closures of the Federal Reserve Banks per federalreserve.gov K.8 (last update 08/07/2026): 01/01, 18/01, 15/02, 31/05, 05/07 (04/07 is a Sunday), 06/09, 11/10, 11/11, 25/11; Saturday holidays 19/06 and 25/12 need no row because the Reserve Banks open on the Friday before). Branches: no official complete list of VietinBank's ~157 branches was obtainable, so 31 branches named in the official weekend-opening PDF (12/2024) were loaded with **temporary codes `TAM-*`** (not VietinBank codes, file `docs/samples/chi_nhanh_tam_tu_pdf_cuoi_tuan.xlsx`). When the official list arrives: import it on màn Chi nhánh, then set the `TAM-*` branches to `ngung` (import never deletes). Never fill real-world data from memory; cite the source.
  - Sample data (simulated, user request 2026-11-27): `docs/samples/mau_khach_hang_gia_lap.xlsx` (5 customers of CN001 + spec examples IL-26-0412, ELC-26-0091A, DP-26-0077, KV-26-0107); loaded into the local DB together with branch CN001 and RM accounts rm01 / rm02 (local password `Demo@2026`). Limits / segments are invented and marked "giả lập".
  - Branch scoping on every customer read/write: head office all; RM/LD_CN own branch only (403 `CUSTOMER_OUT_OF_BRANCH`); other roles refused. Primary RM must be an active RM of the customer's branch (`INVALID_PRIMARY_RM`); it never limits access.
  - Manual entry: customers, obligations (UPAS needs rate + financed days; obligation A shown via `HedgePolicy`), loans, holidays, branches. Excel only: forecast needs, deals, FX history, hedge policy, listed rates (USD + EUR sheets).
  - Workbook import: .xlsx ≤ 5 MB, ≤ 20 000 rows/sheet, spec sheet/column codes; validate everything then write all-or-nothing; a sheet in the file replaces its whole table (including manual rows) except `khach_hang`, which upserts by CIF; unknown `rm` user → warning, wrong role/branch → error; numbers "2,15" / "1.234,5" / "5.000.000", dates yyyy-mm-dd / dd/mm/yyyy (strict) / Excel serial. Audit `DATA_IMPORTED`.
- **Forward pricing engine (`pricing.domain`, ADR-0008, spec 6–9):** pure Java/BigDecimal, no Spring. Spot date = data date + 2 working days (skip Sat/Sun and VN+US holidays); d = calendar days spot→value date (must be > 0, ≤ last tenor else "chuyển Treasury"). gap(d) linear between neighbouring tenors (d ≤ first tenor → first). Customer buys → spot NH bán + gap bán + NIM; customer sells → spot NH mua + gap mua − NIM. điểm = spot × gap/100 × d/365 (unrounded); giá vốn = HALF_UP 0 dp of spot + điểm. Obligation (UPAS × (1 + lãi × ngày/360)), policy 90/60/30% for ≤30/≤90/≤180 days, shortfall = round(A × %) − hedged, proposal = shortfall or open. S₀ = manual rate else listed rate on/before issue date (NH bán for buys, NH mua for sells). Verdict threshold 0,2%; NIM caps floor(S₀ − cost) and floor(… − S₀ × x%); NIM < 0 blocked, outside 10–40 or above caps → warning; scenarios −2…+3% rounded 0 dp. Test vectors = spec examples in `PricingSpecExamplesTest` (keep them). Spot/gap come from the effective USD gap session; EUR is not priced.
- **GĐ2 scope decisions (user, 2026-11-27):** GĐ2a = forward pricing desk for trade obligations only; CCS (spec 10, 16.3) is GĐ2b after 2a is reviewed; forecast needs (DK-…, spec 7.1) get priced with the radar in GĐ3. In GĐ2 the desk only **calculates** (no saving): "Lưu và gửi bản chào" / "Lưu, gửi sau", the NIM reason note and saving the plan rate wait for GĐ4 (plan rate may be typed for comparison only). New permission `PRICING_USE` granted by default to **RM and LD_CN** (head office implicit); branch scoping as in `customer`. The desk uses the effective USD gap session even when its data date is before today, but shows a clear warning with that date (never presented as fresh). Control ② compares the USD amount directly with `customer.derivative_limit_usd` (= han_muc_phai_sinh_con_usd, already the remaining limit); no limit → control fails "chưa có hạn mức phái sinh".
- Still open: rate limiting of login/register, email verification, self-service forgot-password, MFA for TSC, audit retention policy.

## Non-negotiable engineering rules
1. Read relevant source files, tests, docs, and `git status` before editing.
2. For non-trivial work, present a plan covering requirements, affected layers, API/data changes, risks, and tests.
3. Preserve conventions and make the smallest coherent change.
4. Never invent provider names, provider capabilities, licensing rights, rate semantics, market hours, freshness thresholds, retention, or alert guarantees.
5. Never fabricate market data. Keep source and source observation time for every rate.
6. Use Java `BigDecimal`, PostgreSQL `NUMERIC`, and decimal strings at API boundaries for precision-sensitive rate values. Never use Java `double`/`float` for authoritative rate arithmetic or JavaScript `number` for authoritative client-side calculations.
7. Define pair direction explicitly: `BASE/QUOTE` means units of quote currency for one unit of base currency.
8. Distinguish observed time from ingestion time. Store instants as `TIMESTAMPTZ` in UTC.
9. Missing or stale data is not zero and must never be shown as fresh.
10. Do not expose provider credentials, secrets, stack traces, SQL, internal hostnames, or sensitive personal data.
11. External provider calls must have configured timeouts, bounded retries, backoff, and idempotent ingestion.
12. Validate and authorize all untrusted input server-side. Protect public endpoints against abuse.
13. Database changes are append-only migrations. Never edit a migration that may have been applied to a shared environment.
14. Add/update tests for every behavior change. Do not claim tests passed unless run.
15. Do not introduce microservices, message brokers, distributed locks, or caching without a demonstrated requirement.
16. Do not commit, push, deploy, run destructive SQL, or alter production data unless explicitly asked and the exact target/action is confirmed.

## Architecture defaults
- One Angular SPA, one Spring Boot deployable, one PostgreSQL database.
- Backend modules: `rates`, `providers`, `ingestion`, `identity`, `user`, `permission`, `audit`, `branch`, `customer`, `refdata`, `dataimport`, `costprice`, `gapcurve`, `pricing`, `admin`, `system`.
- **Removed features (user request 2026-11-25): "Lịch sử tỷ giá" (rate history) and "Cảnh báo" (alerts)** — no `history`/`alerts` modules, routes, menu items or permissions (`HISTORY_VIEW`, `ALERT_MANAGE` dropped by migration V5). Do not re-add them unless the user asks again.
- Backend layering: API/controller → application/service → domain → persistence/integration adapters.
- Keep provider-specific payloads out of domain models and public API DTOs.
- Use DTOs at API boundaries; never expose JPA entities.
- Keep Angular feature-oriented. Components present UI; services own HTTP access; complex transformations belong in tested pure functions/domain services.
- Use Flyway or the existing migration tool. Do not mix Hibernate schema generation with production migrations.
- Docker Compose is for local development and a simple initial deployment topology, not a substitute for production orchestration/security review.

## FX domain invariants
- Currency codes are uppercase ISO 4217 codes validated against a maintained reference dataset.
- A rate has explicit base, quote, rate value, source, quote type, observed time, and ingestion time.
- `rate > 0`; base and quote differ.
- Preserve source precision; round only for display or an approved business rule.
- Do not compare values unless pair direction, quote type, source context, and timestamps are compatible.
- Label indicative/reference rates clearly. Do not imply they are executable.
- Define provider priority, stale thresholds, refresh frequency, market calendar, and retention through product decisions.
- Preserve history; do not overwrite the only stored observation when a new rate arrives.

## Provider integration
- Each provider has a dedicated adapter implementing an internal port/interface.
- Keep endpoint URLs, credentials, symbols, mappings, rate limits, and provider-specific configuration on the server.
- Do not let a browser supply arbitrary provider URLs (SSRF risk).
- Normalize provider data into a canonical internal model after validating pair, quote type, precision, timestamp, and source identity.
- Respect provider terms, licensing, attribution, quotas, and redistribution restrictions.
- Store ingestion outcomes and expose safe operational status to administrators.
- Do not retry permanent validation/authentication errors. Use bounded retry/backoff for transient failures only.
- Make ingestion idempotent using a provider-appropriate identity key.

## Public application security
- Use HTTPS in deployed environments.
- Define which read endpoints are public and which operations require authentication.
- Use least-privilege roles: anonymous, user, admin (refine only when requirements demand).
- Apply rate limits to public endpoints, login, registration, password reset, and alert creation.
- Configure exact CORS origins; never wildcard origins with credentials.
- If using cookie sessions, use Secure, HttpOnly, SameSite cookies and CSRF protection. If using bearer tokens, define secure storage, expiration, refresh, and revocation; do not store long-lived secrets in localStorage by default.
- Add email verification and abuse protections if public self-registration is enabled.
- Protect admin routes with backend authorization and audit sensitive admin actions.
- Use a secure admin bootstrap process through deployment secrets/one-time setup, never hardcoded credentials.

## Reliability and observability
- Set connect/read/request timeouts for provider and internal HTTP calls.
- Use bounded retries with jitter; avoid retry storms.
- Record provider latency, success/failure, ingestion lag, stale-rate counts, and alert delivery outcomes.
- Use correlation/request IDs and structured logs; redact secrets and personal data.
- Provide health and readiness checks. Do not expose detailed infrastructure information publicly.
- Define backup/restore, migration, and recovery procedures before production launch.

## Definition of done
- Requirements and assumptions are explicit.
- Relevant unit/integration/API/security tests are added or updated.
- Frontend lint/typecheck/build and backend tests/build pass, or failures are reported precisely.
- Migrations are reviewed for compatibility and lock risk.
- API docs, security docs, and operational docs are updated when relevant.
- No secrets, fabricated data, debug code, or unrelated changes.
- Final response lists files changed, decisions, commands/tests run, results, and remaining risks.

## Commands
- Backend (from `backend/`, JDK 17): `JAVA_HOME="/c/Program Files/Java/jdk-17" ./mvnw verify`. `RadarTyGiaApplicationTests` and `AuthFlowTests` use Testcontainers (profile `test`, `src/test/resources/application-test.yml`), so Docker Desktop must be running.
- Run locally: start DB (below), then `SPRING_PROFILES_ACTIVE=local ./mvnw spring-boot:run` → http://localhost:8090, Swagger at http://localhost:8090/swagger-ui.html. Requires git-ignored `backend/src/main/resources/application-local.yml` (copy from `application-local.example.yml`; holds DB password, JWT secret, bootstrap admin).
- Frontend (from `frontend/`): `npm ci`, `npm run lint`, `npx ng test --watch=false`, `npm run build`, `npm start` (dev server on :4200 with API proxy).
  - `ng test` uses `frontend/vitest.config.ts` (`maxWorkers: 2`) via `angular.json` `runnerConfig`: with more forks the busy dev machine hit "Timeout waiting for worker to respond". Do not run lint/test/build in parallel on this machine.
  - After adding new lazy route files, restart `ng serve` if it reported "Could not resolve" before the files existed (the watcher does not recover).
  - Windows gotcha: run tests from a path with an **uppercase** drive letter (`D:\claude\frontend`, e.g. via PowerShell). From `d:/...` Vitest loads modules twice and fails with "Vitest failed to find the runner".
- Compose (from repo root, copy `.env.example` to `.env` first):
  - Validate: `docker compose -f infra/docker/compose.yaml --env-file .env config`
  - Full stack: `docker compose -f infra/docker/compose.yaml --env-file .env up -d --build` → http://127.0.0.1:8081
  - DB only for local backend: add `-f infra/docker/compose.dev.yaml` and `up -d postgres` (binds 127.0.0.1:5433; 5432 is used by a native PostgreSQL 16 on the dev machine).
  - `.env` must define `APP_JWT_SECRET` and, to get a ready admin, `ADMIN_USERNAME`/`ADMIN_PASSWORD`.
- Windows: `curl` in Git Bash and PowerShell 5.1 `Invoke-RestMethod` mangle Vietnamese text (request encoding / response decoding). Send UTF-8 bytes explicitly; check stored data in the DB rather than trusting console output.
  - Never `down -v` without explicit confirmation (deletes the database volume).

## Living requirements (mandatory)
The user's requirements, conditions, and business logic evolve continuously. Whenever the user states or changes a requirement, condition, constraint, convention, or piece of logic, record it **in the same turn** in the right place (see `.claude/rules/00-living-requirements.md`):
- Project-wide rules/decisions → this file.
- Layer-specific rules → the matching file in `.claude/rules/`.
- Workflow changes → the matching skill in `.claude/skills/`.
- Significant decisions → a new ADR in `docs/adr/` and the decision tables in `docs/`.
Then add a dated line to the change log below. Never silently drop or contradict a recorded requirement; if a new request conflicts with one, point out the conflict and ask.

### Requirement change log
- 2026-11-27: Code is hosted in the user's **private** GitHub repository, default branch `main` (renamed from `master`); the spec .docx is included. Push only when the user asks.
- 2026-11-27: GĐ2 decisions: forward desk first (CCS later, forecast needs with GĐ3), calculate-only until GĐ4, `PRICING_USE` for RM + LD_CN, stale gap session → warn not block, derivative limit compared directly. User asked to add US 2027 market holidays (Federal Reserve schedule, with source).
- 2026-11-27: Excel import added to màn Chi nhánh (upsert by ma_cn, no delete). Loaded 31 VietinBank branches from the official weekend PDF with temporary codes TAM-* (incomplete list) and the official VN 2027 holidays.
- 2026-11-27: Listed website rates stay Excel-only (no screen); "Nạp dữ liệu" shows their date range; S₀ source must be shown on the pricing desk (GĐ2).
- 2026-11-27: Tables that have a screen are imported on that screen (customers + obligations + loans on Khách hàng, holidays on Ngày nghỉ); "Nạp dữ liệu" keeps only Excel-only tables. Simulated sample data (branch CN001, rm01/rm02, 5 customers, spec example documents) created on request.
- 2026-11-26: User delegated the choice of manual-entry screens vs Excel-only to the agent (customers are corporate). GĐ1c implemented (ADR-0009): customers / obligations / loans / holidays manual, the rest Excel; branch-scoped customer data; all-or-nothing workbook import.
- 2026-11-26: Spec "Điểm Tựa XNK" v1.14 adopted as the source for remaining features, phased (`docs/ROADMAP-DIEM-TUA-XNK.md`, ADR-0008). Existing cost price + gap curve stay unchanged (user); EUR → chuyển Treasury; no rename / no "Lịch sử tỷ giá" / no login lockout for now.
- 2026-11-26: Five roles TSC_NHAP, TSC_DUYET (both full head-office rights), RM, LD_CN, KH replace TSC/CN/KH (V7). Branch catalogue `branch` + `BRANCH_MANAGE`; RM/LD_CN require an active branch.
- 2026-11-26: Which source tables get manual-entry screens vs Excel-only was delegated to the agent (decision recorded in the roadmap).
- 2026-11-26: Forward pricing engine (`pricing.domain`) added with the spec's worked examples as tests.
- 2026-11-25: Base projects created in `frontend/` and `backend/` (scope: skeleton + PostgreSQL + Docker Compose; no business tables, no auth yet).
- 2026-11-25: Versions confirmed: Java 17, Spring Boot 4.1.3 (instead of 3.5, which is out of support), Maven wrapper, Angular 21.
- 2026-11-25: User requires that every change in requirements/conditions/logic is continuously recorded in CLAUDE.md and `.claude/`.
- 2026-11-25: Swagger UI added (springdoc); sample API `GET /api/v1/info` returns the project name.
- 2026-11-25: `user` module with the standard structure entity / dto / controller / service (interface) / service.impl / repository; this structure is mandatory for new modules.
- 2026-11-25: Roles TSC (Trụ sở chính), CN (Chi nhánh), KH (Khách hàng). Bootstrapped admin = TSC (from env), self-registration = KH, only TSC changes roles.
- 2026-11-25: JWT authentication (access + rotating refresh cookie) chosen over session cookies.
- 2026-11-25: Frontend opens on a login screen; users must register before logging in; after login → `/dashboard`. Whole app requires login (supersedes the public anonymous dashboard in PRODUCT.md).
- 2026-11-25: Local ports: backend 8090, Postgres (Docker dev) 5433, frontend dev 4200.
- 2026-11-25: Local admin password simplified to `1` (local profile only, via `allow-weak-password`); production keeps the 12-72 char rule.
- 2026-11-25: User management + configurable permission matrix (CN/KH editable, TSC fixed all), lock/unlock, reset password, audit log, profile & change password. CN has no user-admin rights by default.
- 2026-11-25: New feature "Bảng giá vốn": bank buy/sell price per foreign currency (quote VND) per data date, one record per currency per date, add/update/delete + multi-select delete; TSC manages, CN views, KH none; hard delete with audit.
- 2026-11-26: Dashboard daily charts (ADR-0007): cost price + gap curve in two stacked charts on a shared date axis, 7/30/90 days, currency selector (USD default), tenor selector (1M default), last session per day, red ≥ 30 bp, empty days stay empty. Chart library Chart.js 4.6.2 (MIT) chosen because ApexCharts ≥ 4 requires a paid licence for a bank.
- 2026-11-26: Gap curve: direct on-screen entry is method 1 (primary), Excel/CSV import is method 2 (secondary); UI reordered accordingly.
- 2026-11-26: New feature "Đường cong gap lãi suất" (USD/VND, 10 fixed tenors, gap or points per side, Δ vs previous session with 30 bp red threshold, Excel/CSV import into a draft, template download, versioned history). Spot per session, suggested from the cost price table. TSC manages, CN views.
- 2026-11-25: After login always redirect to `/dashboard`; `returnUrl`/`safeReturnUrl` removed.
- 2026-11-25: Removed "Lịch sử tỷ giá" and "Cảnh báo" from frontend and backend (pages, routes, menu, packages, permissions; V5 deletes their grants).
- 2026-11-25: UI must look like the Berry Angular dashboard (colors, layout); login/register pages must be attractive. Implemented with the MIT Berry SCSS + Bootstrap 5.3.8, own logo, no fake data.
