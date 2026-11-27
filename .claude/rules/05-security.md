# Security rules

- Treat every external value as untrusted: browser input, provider payloads, headers, files, and database content.
- Enforce authentication and authorization on backend endpoints. Apply least privilege and deny by default.
- Keep secrets out of Git, logs, test fixtures, screenshots, frontend bundles, and generated docs. Use local ignored env files or a secret manager.
- Never disable TLS verification in application code or deployment configuration.
- Restrict CORS to known frontend origins. Do not use wildcard origins with credentials.
- Protect state-changing endpoints against CSRF when cookie-based authentication is used; use secure, HttpOnly, SameSite cookies.
- Use secure password hashing through a vetted framework if local credentials are implemented; prefer established identity providers where appropriate.
- Rate-limit sensitive/public endpoints and bound payload sizes.
- Validate provider URLs against server-side configuration/allow-lists to prevent SSRF.
- Do not expose internal errors, SQL, infrastructure details, or secrets in responses.
- Include authorization, validation, and abuse-case tests for security-sensitive features.
- Authentication (2026-11-25): JWT access tokens (15 min) + rotating hashed refresh tokens in an HttpOnly/Secure/SameSite=Strict cookie scoped to `/api/v1/auth`. Secrets (`APP_JWT_SECRET`, `ADMIN_PASSWORD`, DB password) come only from env or the git-ignored `application-local.yml`/`.env`. Self-registration can never grant CN/TSC. Login errors stay generic. Never log passwords or tokens; DTO `toString()` masks passwords.
- Authorization (2026-11-25, roles updated 2026-11-26): permission matrix is DB-backed and resolved per request; `ROLE_PERMISSION_MANAGE` must stay non-grantable; TSC_NHAP and TSC_DUYET must stay implicit-all and non-editable; keep the last-active-head-office, no-self-lock/role and head-office-target rules with tests. Branch-scoped data (RM/LD_CN) must be filtered by the user's branch on the server; a branch mismatch returns 403 "Khách hàng không thuộc chi nhánh của bạn". Admin actions must be audited without secrets.
- Weak-password exception (2026-11-25): `app.bootstrap.admin.allow-weak-password` exists only for local development (`application-local.yml`). Never set it in committed config, Compose, or deployed environments; release checks must confirm it is false.
- Follow OWASP ASVS and OWASP REST Security Cheat Sheet as verification references.
