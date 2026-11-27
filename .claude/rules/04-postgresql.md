---
paths:
  - "database/**/*.sql"
  - "backend/**/repository/**/*.java"
  - "backend/**/entity/**/*.java"
  - "backend/**/persistence/**/*.java"
---

# PostgreSQL and data rules

- Use PostgreSQL as the source of truth for persisted application data.
- Use `NUMERIC(p,s)` (or deliberate unconstrained `NUMERIC`) for FX rates and monetary amounts; never `REAL`/`DOUBLE PRECISION` for authoritative values.
- Use `TIMESTAMPTZ` for instants and persist UTC. Avoid timezone-naive timestamps for events.
- Add constraints for invariants: positive rate, valid currency code shape, distinct base/quote, non-null source/timestamps, and appropriate uniqueness.
- Index based on real query patterns. Explain why each non-obvious index exists; avoid speculative indexes.
- Use `EXPLAIN (ANALYZE, BUFFERS)` on representative data before claiming a query is optimized. Never run ANALYZE on production without authorization.
- Cost prices (2026-11-25): `cost_price` uses NUMERIC(19,6), DATE `data_date`, CHECKs for positive prices, sell ≥ buy, ISO-shaped currency and quote = 'VND', and UNIQUE (base_currency, quote_currency, data_date). New permission codes need a migration inserting RM/LD_CN/KH defaults into `role_permission` (roles renamed in V7).
- Gap curve (2026-11-26): versions are append-only (no update/delete in the app); child rows `gap_curve_point` with UNIQUE (version_id, tenor) and CHECKs on tenor codes and basis. Concurrent publication is serialized with `pg_advisory_xact_lock`.
- Every schema change gets a new migration with deterministic ordering and a clear description.
- Migrations must be safe for existing data and reviewed for lock duration, table rewrites, and backfill strategy.
- Do not use `SELECT *` in performance-sensitive or long-lived application queries.
- Use keyset pagination for large/high-churn histories when offset pagination becomes costly.
- Define retention/partitioning only after volume and compliance requirements are known.
- Do not delete historical rate observations just to keep one latest value; preserve history unless product requirements explicitly say otherwise.
- Branches (2026-11-26): `branch` (code UNIQUE upper case, CHECKs on code/region/status, audit columns, version); `app_user.branch_id` FK ON DELETE RESTRICT. Branches are deactivated, never deleted. RM/LD_CN branch requirement is enforced in the service (migrated rows have none).
- Customer source data (2026-11-26, V8): foreign-currency amounts NUMERIC(19,2), rates NUMERIC(19,6), percentages NUMERIC(9,4)/(5,2); child tables CASCADE on customer delete; `fx_deal.obligation_ref` links by code without FK; `listed_rate` UNIQUE (currency, rate_date); `market_holiday` UNIQUE (date, market). Imports replace whole child tables (`deleteAllInBatch` + insert) in one transaction.
