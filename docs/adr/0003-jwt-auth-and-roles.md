# ADR-0003: JWT authentication and TSC / CN / KH roles

- Status: Accepted
- Date: 2026-11-25

## Context
The user requires:
- a login screen;
- an initial admin account that exists from the start;
- self-registration for everyone else;
- after login, the dashboard;
- three roles: TSC (Trụ sở chính, head office), CN (Chi nhánh, branch) and KH (Khách hàng, customer).

The project rules forbid hardcoded admin credentials and long-lived tokens in localStorage.

## Options considered
- Session cookie + CSRF: simplest for a same-origin SPA.
- JWT access + refresh tokens: needed if mobile apps or third parties call the API later. **Chosen by the user.**

## Decision
- **Roles:** one role per user. The admin is created with TSC. Self-registered users are always KH. Only TSC can change roles, and nobody can change their own role.
- **Access token:** HS256 JWT valid for 15 minutes, signed with `APP_JWT_SECRET` (at least 32 bytes). It carries the `role` claim. The SPA keeps it in memory only.
- **Refresh token:** an opaque 256-bit value, stored only as a SHA-256 hash in `refresh_token`.
  - It is sent in the `rtg_refresh` cookie: HttpOnly, Secure, SameSite=Strict, Path=/api/v1/auth, valid for 7 days.
  - Each refresh replaces it with a new token (rotation).
  - Presenting an already-rotated token again revokes all of that user's tokens.
  - Logout and role changes revoke tokens.
- **CSRF:** protection is disabled. API calls authenticate with the `Authorization` header, not cookies. The only cookie is SameSite=Strict and limited to the auth endpoints.
- **Initial admin:** `AdminBootstrap` creates a TSC account from `ADMIN_USERNAME`/`ADMIN_PASSWORD` when it is missing. It never overwrites an existing account.
- **App access:** the whole frontend requires login. This replaces the earlier "public anonymous dashboard" direction.

## Consequences
- A disabled user or a role change takes effect on access tokens only when they expire (≤ 15 minutes).
- Rotating `APP_JWT_SECRET` invalidates all access tokens. Refresh tokens remain valid and issue new access tokens.
- Still open:
  - rate limiting of login and registration;
  - email verification and password reset;
  - MFA for TSC;
  - an audit trail for role changes;
  - a decision on whether any rate data should be public again.
