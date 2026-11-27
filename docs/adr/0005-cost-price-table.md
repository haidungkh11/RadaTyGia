# ADR-0005: Bảng giá vốn (cost price table)

- Status: Accepted
- Date: 2026-11-25

## Context
The user asked for a "bảng giá vốn" with:
- bank buy and sell prices, a data date, and created/modified time and user;
- a sidebar entry and a table;
- an "add" button above the table, plus update and delete, including deleting several selected records at once.

Decisions confirmed by the user:
- A foreign currency is chosen per record and the quote currency is always VND.
- One record per currency per data date.
- TSC manages, CN can view, KH has no access.
- Delete is a hard delete, recorded in the audit log.

## Decision
- **Storage:** table `cost_price` with `NUMERIC(19,6)` prices and a `DATE` data date. A unique constraint on `(base_currency, quote_currency, data_date)`. CHECK constraints: positive prices, sell ≥ buy, quote = VND.
- **Audit columns:** created/modified time and user are filled by Spring Data JPA auditing, using the injected UTC `Clock` and the authenticated username.
- **Concurrent edits:** optimistic locking with `@Version`. The update request carries the version it read; a stale version returns 409.
- **Permissions:** `COST_PRICE_VIEW` and `COST_PRICE_MANAGE`, with CN getting VIEW by default.
- **Delete:** single and bulk delete (up to 100 ids). Each deletion writes an audit event containing the deleted values.
- **Prices in transit:** sent as decimal strings and validated by regex. Extra decimal places are rejected rather than rounded.

## Consequences
- Several prices per currency per day (e.g. intraday) would need a schema change.
- Deleted rows can only be reconstructed from the audit log details.
- The precision limits (13 integer and 6 fraction digits) are a technical default. Change them via migration if the business needs otherwise.
