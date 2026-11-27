# ADR-0007: Biểu đồ biến động theo ngày trên dashboard (cost price + gap curve)

- Status: Accepted
- Date: 2026-11-26

## Context
The user asked for charts on the dashboard showing the daily ups and downs of the cost price table and of the gap
curve, combined in one chart if they are related. They are related through USD/VND spot: a gap session's spot is
suggested from the USD cost price. Their units differ, though: cost price is VND per 1 unit of currency (about 25,700),
while the gap is %/năm (about 2%).

The user chose the recommended option for each question:
- **Layout:** two charts stacked on the same calendar-day axis (top: cost price, bottom: gap), not a dual-axis chart.
- **Gap content:** one selectable tenor (default 1M) with gap mua and gap bán lines. The tooltip shows the Δ bp versus
  the previous date that has data, and a red marker appears when |Δ| ≥ 30 bp. When a day has several sessions, the
  last session of that day is used.
- **Range and currency:** 7/30/90 days ending today (default 30), and a currency selector (default USD) listing the
  currencies that have cost prices. Days without data stay empty: no interpolation and no zero.
- **Library:** ApexCharts was proposed first, but its current releases (8.x) are dual-licensed. They are free only for
  organisations under USD 2M revenue or budget, so a bank needs a paid licence. The last MIT release, 3.54.1, is
  unmaintained. The user chose **Chart.js 4.6.2 (MIT)**.

## Decision
- **Backend:** two read-only endpoints. Neither needs a migration or a new permission code.
  - `GET /api/v1/gap-curves/series?tenor&from&to` (GAP_CURVE_VIEW):
    - returns, for each data date in the range, the points of the last version published that day (max id);
    - Δ is computed server-side with `GapMath.delta` against the previous data date, looked up before `from` for the
      first point;
    - the range may be at most 366 days, otherwise `DATE_RANGE_TOO_LONG`; other errors are `INVALID_TENOR` and
      `INVALID_DATE_RANGE`.
  - `GET /api/v1/cost-prices/currencies` (COST_PRICE_VIEW) returns the distinct base currencies, A→Z.
- **Cost price data:** the existing `GET /cost-prices` with `baseCurrency/from/to`, size 100 (90 days ≤ 90 rows), plus
  a size-1 query ending the day before `from` to get the first point's Δ. The VND Δ is computed exactly with
  `subtractDecimal`. No alert threshold exists for cost prices, so none is shown.
- **Frontend:**
  - `shared/ui/LineChart` lazy-loads Chart.js (separate chunk, about 63 KB gzip) and registers only the line-chart
    parts. The colours are Berry preset-1: primary for buy, secondary for sell, danger for alerts.
  - The y-axis has a fixed width so the stacked charts line up day by day.
  - `features/dashboard/DailyCharts` is shown only with COST_PRICE_VIEW and/or GAP_CURVE_VIEW; each chart has its own
    permission. KH sees nothing by default.
  - Pure functions are in `daily-charts.model.ts`, with unit tests.
- **Plotting exception to "no `number` for prices":** canvas charts need numeric pixel positions, so `plotValue()` is
  the only place where a decimal string becomes a JS `number`, and only for plotting. Tooltips, the "Mới nhất" line and
  Δ values always use the original decimal strings (`formatDecimalVi`, `subtractDecimal`, server Δ).

## Consequences
- With little data, the charts show isolated points. Lines appear only between consecutive days with data, as intended.
- The 30 bp alert threshold is reused from the gap curve (still an open product parameter).
- Upgrading Chart.js beyond 4.x needs approval and a licence re-check. Never switch to ApexCharts ≥ 4 without a
  commercial licence decision.
