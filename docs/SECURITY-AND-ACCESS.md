# Security and access model

## Threat model baseline
Radar Tỷ Giá is Internet-facing. Assume anonymous traffic, automated scraping, credential stuffing, abusive alert creation, malicious inputs, and attempts to access admin/provider configuration.

## Roles and permissions
Roles (ADR-0008, 2026-11-26): TSC_NHAP / TSC_DUYET = Trụ sở chính (nhập / duyệt), RM = cán bộ KDNT chi nhánh, LD_CN = lãnh đạo chi nhánh (chỉ xem), KH = khách hàng doanh nghiệp. The whole app requires login.

| Capability | Anonymous | KH | RM / LD_CN | TSC_NHAP / TSC_DUYET |
|---|---:|---:|---:|---:|
| Login / register (as KH) | Yes | — | — | — |
| View dashboard | No | Yes | Yes | Yes |
| View cost prices / gap curve | No | Default no (configurable) | Default yes | Yes |
| Add / update / delete cost prices, publish gap curve | No | Default no (configurable) | Default no (configurable) | Yes |
| View own profile (`/users/me`) | No | Yes | Yes | Yes |
| List / create / edit / lock users, reset passwords | No | Default no (configurable) | Default no (configurable) | Yes |
| Manage branches | No | Default no (configurable) | Default no (configurable) | Yes |
| Configure permission matrix | No | Never | Never | Yes |
| View audit log | No | Default no (configurable) | Default no (configurable) | Yes |
| Manage provider settings | No | No | No | Yes |
| View ingestion operations | No | No | TBD | Yes |

RM / LD_CN / KH permissions are configurable by head office (ADR-0004); both head-office roles always have everything. Other operators can never act on head-office accounts or grant head-office roles. RM and LD_CN must belong to an active branch; branch-scoped data must be filtered by that branch on the server (spec 3.4).

Backend authorization is mandatory on every protected endpoint. Deny by default.

## Authentication decisions to make
- Choose an established OIDC/OAuth2 identity provider or a carefully designed local-account system.
- Decide open registration versus invite-only.
- Define email verification, password reset, MFA requirement for admins, session/token expiration, revocation, and account recovery.
- Define a secure initial-admin bootstrap process using deployment secrets or a one-time controlled operation.
- Never hardcode default credentials.

## API protections
- HTTPS only in deployed environments.
- Exact CORS allow-list.
- Rate limits for public read endpoints, login, registration, password reset, and alert writes.
- Bounded request sizes, query ranges, pagination, and validation.
- Prevent IDOR: users can only access their own alerts/profile unless admin policy permits.
- Use CSRF protection for cookie-based sessions.
- Do not put long-lived tokens in browser localStorage by default.
- Redact sensitive data from logs and error responses.

## Provider security
- Provider credentials stay server-side in a secret manager/environment injection.
- Provider endpoints are configured/allow-listed by operators; never accept arbitrary user-supplied URLs.
- Restrict outbound network access where feasible.
- Rotate credentials and document quota/credential failure handling.
- Do not expose secrets through admin APIs or UI.

## Admin security and audit
- Require strong authentication; consider MFA.
- Apply least privilege and separate routine user functions from admin functions.
- Audit role changes, provider configuration changes, manual ingestion actions, and security-sensitive operations.
- Audit records must avoid storing secrets or unnecessary personal data.

## Verification checklist
- Anonymous caller cannot access user/admin endpoints.
- User A cannot read or modify User B's alerts.
- Non-admin cannot access admin endpoints by direct HTTP request.
- Public APIs enforce query limits and rate limits.
- CORS and CSRF behavior matches the selected auth mechanism.
- No secrets appear in frontend bundles, logs, API responses, or repository history.
