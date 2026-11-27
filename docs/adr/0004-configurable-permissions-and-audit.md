# ADR-0004: Configurable role permissions and audit trail

- Status: Accepted
- Date: 2026-11-25

## Context
The user asked for user management and authorization. They chose:
- a **configurable permission matrix**;
- user administration (create, edit, change role, lock/unlock, reset password);
- an audit log;
- a self-service profile;
- **CN gets no user-administration rights** (by default).

The roles stay TSC, CN and KH (ADR-0003).

## Decision
- **Permissions:** an enum of permission codes. CN and KH grants are stored in `role_permission` and edited by TSC.
- **TSC:** implicitly holds every permission and is never stored, so the head office cannot lock itself out.
- **`ROLE_PERMISSION_MANAGE`:** cannot be granted to other roles.
- **Hierarchy rules, enforced server-side:**
  - only TSC may act on TSC accounts or grant TSC;
  - users cannot change their own role or lock themselves;
  - the last active TSC cannot be demoted or locked.
- **Authorities per request:** they are loaded from the database on every request rather than from JWT claims. Lock, role and matrix changes therefore apply immediately, at the cost of 1–2 small queries per request.
- **Audit:** `audit_event` rows are written in the same transaction as each sensitive change (user admin, profile, password, permission edits).

## Consequences
- New features must define a permission code and default grants (migration) instead of checking role names.
- The per-request DB lookups are acceptable for the monolith. Revisit with a measured need, for example a short-lived cache with explicit invalidation.
- Audit retention and export are still open decisions.
