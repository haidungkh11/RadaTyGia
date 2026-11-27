---
paths:
  - "frontend/**/*.ts"
  - "frontend/**/*.html"
  - "frontend/**/*.scss"
  - "frontend/**/*.json"
---

# Angular frontend rules

- Follow the official Angular style guide and the conventions already present in this repository.
- Prefer standalone components and feature-oriented organization when compatible with the installed Angular version.
- Use strict TypeScript settings. Avoid `any`; use `unknown` and narrow types when input is untrusted.
- Keep components focused on presentation and user interaction. Put HTTP access in feature services and complex transformations in pure functions/domain utilities.
- Use typed reactive forms for non-trivial forms. Validate on both client and server.
- Use RxJS for observable async streams and Angular signals for local/reactive UI state where they fit; do not mix state mechanisms without a reason.
- Unsubscribe/clean up long-lived subscriptions using framework-supported lifecycle patterns.
- Never put secrets, provider API keys, or privileged credentials in Angular environment files or browser code.
- Do not calculate authoritative FX conversions using binary floating point. Display decimal values from the API; if client-side formatting is needed, use a decimal-safe approach and test it.
- Handle loading, empty, stale, unavailable, and error states explicitly. Do not show stale data as live.
- Provide accessible labels, keyboard operation, visible focus, semantic HTML, and responsive layouts.
- Avoid direct DOM manipulation and unsafe HTML. Sanitize/avoid untrusted HTML.
- Add component/service tests for meaningful behavior; test formatting and rate-direction logic independently.
- Keep templates simple. Move complex expressions and business logic out of templates.
- UI (2026-11-25): follow the Berry dashboard look (Bootstrap 5 + Berry SCSS in `src/scss`, preset-1 colors, Tabler `ti ti-*` icons). Reuse `AdminLayout`, `AuthShell`, `BrandLogo` and Berry classes instead of custom CSS; keep component styles under the 4 kB budget and put global overrides in `src/styles.scss`. Do not add ng-bootstrap/jQuery; implement toggles/dropdowns with signals. Never render invented figures or charts — use empty states until real data exists. Verify visual changes with screenshots at desktop (1440px) and mobile (390px) widths.
- Auth (2026-11-25): use `core/auth/AuthService` (signals `user`, `isAuthenticated`, `hasRole`). The access token is in memory only; never write tokens to localStorage/sessionStorage. `authInterceptor` adds the Bearer token and does one refresh-and-retry on 401. Protect routes with `authGuard`, guest-only pages with `guestGuard`, permission pages with `permissionGuard(...)`. After a successful login always `navigateByUrl('/dashboard', { replaceUrl: true })`; do not add `returnUrl`/deep-link-back behaviour (user requirement 2026-11-25). Show role-dependent UI with `hasRole`/`can` (UX only).
- Permissions UI (2026-11-25): gate menu items (`core/layout/navigation.ts` `permission`), routes (`permissionGuard`) and action buttons (`AuthService.can`) by permission codes, not role names; hide actions on head-office rows (`isHeadOfficeRole`) for other operators and on the user's own row for role/lock; use `ALL_ROLES`/`ROLE_LABELS`/`requiresBranch` from `auth.models` instead of hard-coded role lists (roles changed 2026-11-26, ADR-0008). Use `shared/ui` Modal/Toast/Pagination for admin screens.
- Decimals (2026-11-25): keep prices as strings end-to-end; validate with the backend regex, compare with `compareDecimalStrings`, display with `formatDecimalVi` (vi-VN "." thousands, "," decimals) and calendar dates with `formatIsoDateVi`. Never use `Number()`/`parseFloat` on prices. Bulk actions use row checkboxes + a confirm modal listing the affected records.
- Gap curve / decimal math (2026-11-26): arithmetic on prices/gaps uses `shared/decimal-math.ts` (BigInt, HALF_UP like Java); keep its spec vectors identical to backend `GapMathTest`. Inputs for gaps accept "," or "." (no thousands separators) and display with ","; derived (non-entered) cells are styled `.derived` (italic). Draft logic lives in pure functions (`features/gap-curve/gap-draft.ts`) with unit tests; components only wire signals.
- Parameter-table entry (2026-11-26): direct on-screen entry is the primary method and is presented first ("Cách 1"); file import is secondary ("Cách 2", outline/link buttons) and only fills the same editable draft. Mark malformed values red immediately, but flag empty required cells only after the user presses the save button (`submitted` signal); keep the save button enabled and list blocking errors on click.
- Charts (2026-11-26, ADR-0007): use `shared/ui/LineChart` (Chart.js 4.6.2, MIT, lazy `import('chart.js')`, register only needed controllers). Never add ApexCharts ≥ 4 (paid licence for the bank) or another chart library without approval and a licence check. Berry colours from `CHART_COLORS` (primary = buy, secondary = sell, danger = alert). Convert decimal strings to `number` only via `plotValue()` for plotting; tooltips/labels use the original strings with `formatDecimalVi`, and deltas come from the server or `subtractDecimal`. Missing days are `null` (gap in the line), never 0. Charts stacked on a shared date axis must use the same `labels` and the fixed y-axis width. Put series-building logic in pure, tested functions; show an explicit empty state instead of an empty chart.
- Forms (2026-11-25): typed `NonNullableFormBuilder` forms whose client validators mirror the backend DTO constraints. Show backend `errors[]` field messages from `toApiError`.
- Base conventions (2026-11-25): Angular 21 standalone and zoneless with `OnPush`. Features live in `src/app/features/<feature>/<feature>.page.ts` and are lazy-loaded from `app.routes.ts`. Get the API base URL from the `API_BASE_URL` token, convert HTTP errors with `toApiError`, and type rate values as `DecimalString`. UI text is Vietnamese. Run tests from an uppercase-drive path (`D:\...`).
- Customer data UI (2026-11-26): customer screens never filter by branch on the client for security (the backend scopes); head office gets a branch filter. Decimal inputs use `normalizeDecimalInput` + the backend patterns (`AMOUNT_PATTERN`, `RATE_PATTERN`, `PCT_PATTERN`) and stay strings. Import screens show the per-sheet check report, disable loading while any error exists, and confirm with a dialog listing the tables and rows to be replaced.
- Excel import placement (2026-11-27, user requirement): a table that has its own screen is imported on that screen via `features/data-import/ExcelImportDialog` (outline "Nạp Excel" button next to the primary add button); the central `/data-import` page only lists Excel-only tables. Reuse `ImportReportView`, `canApplyReport`, `loadableSheets`.
