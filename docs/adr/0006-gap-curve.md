# ADR-0006: Đường cong gap lãi suất (interest-rate gap curve)

- Status: Accepted
- Date: 2026-11-26

## Context
The user supplied a screenshot of a gap parameter table:
- 10 fixed tenors;
- gap %/năm and points (VND) for both mua and bán;
- Δ versus the previous session, with ≥ 30 bp shown in red;
- Excel/CSV import into a draft, a template download, a "Cập nhật" button and a history link.

Decisions confirmed by the user:
- Spot is entered per session and suggested from the cost price table.
- USD/VND only.
- Every update creates a new session and history is kept.
- Permissions follow the cost price table (TSC manages, CN views).

## Decision
- **Storage:** `gap_curve_version` (data date, spot buy/sell, created by/time) with 10 `gap_curve_point` rows. Gap uses `NUMERIC(9,4)`, points `NUMERIC(15,0)`, and the row stores which value was entered (basis).
- **Formulas:** points = spot × gap / 100 × days / 365, rounded HALF_UP to whole VND. The inverse gives the gap rounded HALF_UP to 4 decimals. They are implemented twice, with BigDecimal (backend, authoritative) and BigInt (frontend preview), and both are tested against the same vectors.
- **Effective session:** the latest by (data date, id).
  - Publication requires the client to pass the id it compared against (optimistic check).
  - Publications are serialized with an advisory lock.
  - A data date earlier than the effective session's is rejected.
- **Import:** the backend parses the upload (Apache POI / CSV) and returns a draft only. Errors carry cell references. When a row has both gap and points, the gap wins.
- **Template:** an .xlsx prefilled with the effective session.

## Consequences
- Sessions are immutable. Fixing a mistake means publishing a corrected session, which is again audited and kept in history.
- Supporting other currencies would need a currency column, per-currency effective-session lookup and UI selection.
- The rounding rules and the 30 bp threshold are product parameters. Changing them needs code and test updates on both sides.
