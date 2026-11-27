---
paths:
  - "backend/**/*.java"
  - "backend/**/*.xml"
  - "backend/**/*.yml"
  - "backend/**/*.yaml"
  - "backend/**/*.properties"
---

# Java and Spring Boot rules

- Follow the repository's Java version and Spring Boot version. Do not upgrade either without approval and compatibility review.
- Use constructor injection; avoid field injection.
- Keep controllers thin: HTTP mapping, request validation, delegation, response mapping.
- Use request/response DTOs; never serialize JPA entities directly.
- Put business rules in application/domain services, not controllers or repositories.
- Use `BigDecimal` for rates and monetary values. Construct from strings, define precision/scale intentionally, and specify rounding mode only where the business rule requires it.
- Use `@Valid`/Bean Validation for request validation and domain validation for invariants.
- Use explicit transaction boundaries in application services. Keep transactions short; never hold a DB transaction open during slow external HTTP calls.
- Use pagination and bounded result sizes for list endpoints.
- Use parameterized repository methods; avoid string-concatenated SQL.
- Map exceptions centrally to a stable error response (for example Problem Details). Never return stack traces.
- Configure connect/read/request timeouts for provider clients. Use bounded retries with backoff only for safe/idempotent calls.
- Do not swallow exceptions. Preserve causes and add useful structured context without secrets.
- Add unit tests for domain logic and integration tests for persistence/API behavior.
- Module structure (mandatory, 2026-11-25): `entity/`, `dto/`, `repository/`, `service/` (interface), `service/impl/` (`*ServiceImpl`), `controller/`. Follow `vn.radartygia.user` as the reference. Controllers inject the service interface only.
- Security (2026-11-25): stateless JWT resource server in `identity.security.SecurityConfig`, deny by default. Add every new public endpoint explicitly to the `permitAll` list. Roles are TSC_NHAP/TSC_DUYET/RM/LD_CN/KH (ADR-0008); never authorize by role name — use permissions; use `Role.isHeadOffice()` / `requiresBranch()` for hierarchy rules in services. Read the current user from `Authentication#getName()` (username), never from request bodies.
- Permissions (2026-11-25): protect endpoints with `@PreAuthorize("hasAuthority('<PERMISSION>')")`, never by role name. Add new codes to `permission.entity.Permission` plus a migration for RM/LD_CN/KH defaults; keep head office implicit. Put hierarchy checks (head-office-only targets, self-actions, last head-office account, branch required) in the service layer, and record sensitive changes with `AuditService` in the same transaction.
- Monetary/rate fields (2026-11-25): accept decimals as JSON strings validated by regex (no exponent, bounded integer/fraction digits), parse with `new BigDecimal(String)`, normalize with `setScale(<column scale>, RoundingMode.UNNECESSARY)` (reject, never round), and return `toPlainString()`. Use `@Version` + explicit version in update requests for user-edited records; use JPA auditing for created/modified columns.
- File import (2026-11-26): parse uploads server-side (Apache POI for .xlsx, plain parsing for .csv), cap size (multipart 1 MB), accept only known extensions, read numeric cells with `BigDecimal.valueOf(double)` (shortest repr) and validate scale, and report every problem with a cell/line reference via `ApiException(..., List<FieldError>)` → Problem Details `errors[]`. Imports never persist by themselves. Write invisible characters as escapes (`\uFEFF`, `\u00A0`), never raw.
- Time-series reads (2026-11-26): chart endpoints are read-only, guarded by the feature's VIEW permission, take ISO `from`/`to` dates with a bounded range (gap series ≤ 366 days → `DATE_RANGE_TOO_LONG`, `from > to` → `INVALID_DATE_RANGE`), return decimals as plain strings, and compute business deltas server-side with the same domain function as the detail screen (e.g. `GapMath.delta`), including the point before `from` for the first Δ.
- Swagger (2026-11-25): annotate controllers with `@Tag` and operations with `@Operation`; protected controllers add `@SecurityRequirement(name = "bearerAuth")`.
- Base conventions (2026-11-25): Spring Boot 4.1.3 / Java 17, package `vn.radartygia.<module>`. Report errors through `shared.web.GlobalExceptionHandler` and add stable codes to `ErrorCodes`. Inject `java.time.Clock` instead of `Instant.now()`. Configure CORS only through `app.cors.allowed-origins`.
- Pure domain calculation (2026-11-26): business formulas without persistence live in `<module>.domain` as framework-free final classes/records (BigDecimal only, no Spring/JPA), throw a module exception with a stable code (e.g. `PricingException`) that services translate into `ApiException`, and are tested with the spec's worked examples (`pricing.domain.PricingSpecExamplesTest`).
- Branch-scoped data (2026-11-26): services take the actor username, resolve it with `UserService.findRef`, and check `UserRef.seesAllBranches()` / branch id before every read or write (403 `CUSTOMER_OUT_OF_BRANCH`). New user-edited entities extend `shared.persistence.AuditedEntity`. Workbook imports (`dataimport`) validate the whole file first (typed rows, `CellValues` parsing, "Dòng n, cột c: …" messages, max 30 per sheet) and write all-or-nothing in one transaction.
- Import scopes (2026-11-27): every workbook import goes through `DataImportService` with an `ImportScope`; add the sheet to exactly one scope (the screen that owns the table) and expose `/<resource>/import`, `/validate`, `/template` guarded by that screen's manage permission.
