-- V1: baseline migration.
-- Intentionally creates no business tables. Domain tables (currency, rate_source, fx_rate, ...) will be added
-- in later append-only migrations once provider, rate-semantics and precision decisions are confirmed
-- (see docs/DECISIONS-TO-CONFIRM.md). Never edit this file after it has been applied to a shared environment.
SELECT 1;
