# Architecture — Radar Tỷ Giá

## Decision summary
- Style: modular monolith.
- Client: Angular SPA.
- Server: Java Spring Boot REST API plus scheduled ingestion.
- Database: PostgreSQL.
- Deployment: Docker Compose for local development and initial simple deployment.
- External data: one or more FX providers behind provider adapters.

Do not split into microservices until evidence supports independent scaling, deployment, or ownership.

## Runtime topology
1. Browser accesses Angular over HTTPS.
2. Angular calls the Spring Boot API.
3. Spring Boot reads normalized observations and user configuration from PostgreSQL.
4. Ingestion scheduler invokes configured provider adapters from the backend network.
5. Provider responses are normalized, validated, and persisted.
6. Alert evaluation runs when qualifying observations arrive or on a documented schedule.
7. Admin UI reads sanitized operational status and manages non-secret configuration.

The browser must never call a licensed provider directly when doing so would expose credentials or bypass server-side controls.

## Backend modules
- `rates`: latest-rate query and canonical rate domain.
- `providers`: provider ports, provider-specific adapters, normalization.
- `ingestion`: scheduling, idempotency, retry/backoff, run status.
- `user`, `permission`: accounts and the configurable role → permission matrix.
- `costprice`: bảng giá vốn (manual bank buy/sell prices per currency per data date).
- `identity`: authentication integration, user identity, roles.
- `admin`: administrative use cases and safe configuration management.
- `audit`: records sensitive admin/security actions where required.

Keep modules cohesive and avoid cyclic dependencies.

## Frontend features
- `dashboard`: public latest-rate view.
- `cost-prices`: bảng giá vốn.
- `profile`: self-service profile.
- `admin`: protected administration.
- `core`: routing, auth/session integration, HTTP interceptors, app shell.
- `shared`: reusable UI primitives; do not place feature business logic here.

## Public/private API boundary
Public read endpoints may include currencies, configured public pairs, latest rates, and permitted history. Apply rate limits and bounded query ranges.
Authenticated endpoints include personal profile, watchlist, and alert CRUD.
Admin endpoints include user/role administration, provider configuration metadata, and ingestion operations.
All authorization decisions are made by Spring Security/backend policy. Hiding Angular routes is only a UX measure.

## Provider ingestion flow
1. Scheduler triggers a provider-specific fetch.
2. Adapter calls a server-configured endpoint with timeout and bounded retry.
3. Provider payload is mapped to canonical observations.
4. Validation checks currency pair, quote type, positive decimal, timestamp, and source identity.
5. Ingestion deduplicates using a provider-appropriate identity key.
6. Persist observation and ingestion outcome.
7. Evaluate relevant alert rules and create deduplicated alert events.
8. Publish safe operational metrics/status.

Never assume provider records are unique by timestamp alone.

## Conceptual data model
- `currency`: ISO code, name, minor unit metadata if required, active flag.
- `rate_source`: source code, display name, type, attribution metadata, enabled flag. No plaintext secret columns.
- `fx_rate`: id, base_currency, quote_currency, rate NUMERIC, quote_type, source_id, observed_at TIMESTAMPTZ, ingested_at TIMESTAMPTZ, provider_record_id/idempotency identity, quality metadata.
- `app_user`: identity-provider subject or local account reference, email/username as appropriate, status, created_at.
- `user_role`: user/role mapping, unless roles are managed externally.
- `watchlist_item`: user_id, pair, sort_order.
- `alert_rule`: user_id, pair, condition, threshold NUMERIC, enabled, notification preference, created_at.
- `alert_event`: rule_id, rate_id, evaluated_at, status, deduplication key.
- `ingestion_run`: source_id, run_id, started_at, finished_at, outcome, counts, sanitized error category.
- `audit_event`: actor, action, target, timestamp, correlation ID, safe metadata.

This is conceptual. Finalize identity strategy, constraints, uniqueness, retention, and indexing from actual provider semantics and query patterns before migrations.

## API sketch
- `GET /api/v1/currencies`
- `GET /api/v1/rates/latest?base=USD&quote=VND`
- `GET /api/v1/rates/history?base=USD&quote=VND&from=...&to=...`
- `GET /api/v1/rate-sources` (only public-safe metadata)
- `GET /api/v1/me`
- `GET|POST /api/v1/me/alerts`
- `PATCH|DELETE /api/v1/me/alerts/{id}`
- `/api/v1/admin/**` for admin-only operations

These are proposed routes, not a final contract. Define auth, pagination, error model, query limits, and OpenAPI before implementation.

## Docker topology
Initial Compose services:
- `frontend`: built Angular static assets served by a web server/reverse proxy.
- `backend`: Spring Boot application.
- `postgres`: private database service with named persistent volume.
Optional later:
- `redis`: only if measured cache/rate-limit/session requirements justify it.
- reverse proxy/TLS termination: choose based on target hosting environment.

Do not expose PostgreSQL to the public Internet. In production, keep secrets in deployment secret management, not committed Compose files.

## Reliability and observability
- Health and readiness checks.
- Provider timeout, bounded retry/backoff, and idempotency.
- Metrics: provider latency/success/failure, ingestion lag, stale-rate count, alert evaluation/delivery outcomes.
- Structured logs with correlation IDs and redaction.
- Backup/restore and migration runbook.
- Resource limits and log rotation for production Compose deployment.
