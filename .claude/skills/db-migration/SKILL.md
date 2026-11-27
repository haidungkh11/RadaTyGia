---
name: db-migration
description: Design, implement, and review PostgreSQL schema migrations for Radar Tỷ Giá.
---

# PostgreSQL migration workflow

1. Inspect current schema, migration tool, migration history, entity mappings, and query patterns.
2. State the reason for the change and expected data volume.
3. Create a new append-only migration; never edit an applied migration.
4. Define data types, nullability, defaults, checks, foreign keys, unique constraints, and indexes intentionally.
5. For rate data, preserve decimal precision, pair direction, provider/source identity, observation time, and ingestion time.
6. Assess lock duration, table rewrite risk, backfill size, and deployment compatibility.
7. Make application code compatible with both pre- and post-migration states when a rolling deployment requires it.
8. Test migration from an empty database and, when feasible, from a representative prior schema/data snapshot.
9. Document rollback limitations. Prefer a safe forward fix over destructive rollback for data migrations.
10. Never run against production or shared environments without explicit confirmation.
