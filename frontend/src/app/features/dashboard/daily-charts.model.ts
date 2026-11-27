import { subtractDecimal } from '../../shared/decimal-math';
import { formatDecimalVi, formatIsoDateVi } from '../../shared/decimal-string';
import { CostPrice } from '../cost-prices/cost-price-api.service';
import { GapSeriesPoint } from '../gap-curve/gap-curve-api.service';

/** Selectable chart ranges (calendar days, ending today). */
export const RANGE_OPTIONS = [7, 30, 90] as const;
export type RangeDays = (typeof RANGE_OPTIONS)[number];

/** Today's calendar date in the browser's time zone, "YYYY-MM-DD". */
export function localTodayIso(now: Date): string {
  const y = now.getFullYear();
  const m = String(now.getMonth() + 1).padStart(2, '0');
  const d = String(now.getDate()).padStart(2, '0');
  return `${y}-${m}-${d}`;
}

/** The `count` consecutive calendar dates ending at `endIso` (inclusive), oldest first. Pure Y-M-D arithmetic. */
export function datesEnding(endIso: string, count: number): string[] {
  const [y, m, d] = endIso.split('-').map((part) => Number.parseInt(part, 10));
  const out: string[] = [];
  for (let i = count - 1; i >= 0; i--) {
    const day = new Date(Date.UTC(y, m - 1, d - i));
    out.push(day.toISOString().slice(0, 10));
  }
  return out;
}

/** The calendar date before `iso`. */
export function previousDate(iso: string): string {
  return datesEnding(iso, 2)[0];
}

/**
 * Converts a decimal string to a JS number for **plotting only** (pixel position of a point). Never use the result
 * for arithmetic, comparisons or display — tooltips and labels use the original strings.
 */
export function plotValue(value: string): number {
  return Number(value);
}

/** "+15" / "-2,5" / "0" in vi-VN format. */
export function signedVi(value: string): string {
  const v = formatDecimalVi(value);
  return value.startsWith('-') || /^0+(\.0+)?$/.test(value) ? v : `+${v}`;
}

/** Short x-axis label "dd/MM". */
export function shortDateLabel(iso: string): string {
  return formatIsoDateVi(iso).slice(0, 5);
}

// ------------------------------------------------------------------ cost prices

export interface CostPriceDay {
  date: string;
  /** null = no record for that date (shown as a gap, never as 0). */
  row: CostPrice | null;
  /** VND change vs the previous date that has a record (null if none known). */
  deltaBuy: string | null;
  deltaSell: string | null;
}

/**
 * One entry per date of `dates`. Δ compares with the previous record, which may be `before` (the last record
 * before the range) for the first record in the range.
 */
export function costPriceDays(dates: readonly string[], rows: readonly CostPrice[], before: CostPrice | null): CostPriceDay[] {
  const byDate = new Map(rows.map((r) => [r.dataDate, r]));
  let previous = before;
  return dates.map((date) => {
    const row = byDate.get(date) ?? null;
    if (!row) {
      return { date, row: null, deltaBuy: null, deltaSell: null };
    }
    const day: CostPriceDay = {
      date,
      row,
      deltaBuy: previous ? subtractDecimal(row.bankBuyPrice, previous.bankBuyPrice) : null,
      deltaSell: previous ? subtractDecimal(row.bankSellPrice, previous.bankSellPrice) : null,
    };
    previous = row;
    return day;
  });
}

// ------------------------------------------------------------------ gap series

export interface GapDay {
  date: string;
  /** null = no session that day. */
  point: GapSeriesPoint | null;
}

export function gapDays(dates: readonly string[], points: readonly GapSeriesPoint[]): GapDay[] {
  const byDate = new Map(points.map((p) => [p.dataDate, p]));
  return dates.map((date) => ({ date, point: byDate.get(date) ?? null }));
}

/** Δ text for a tooltip: "+25 bp" (and "≥ 30 bp" marker handled by the caller), "không đổi", or "" if unknown. */
export function gapDeltaText(delta: GapSeriesPoint['deltaBuy']): string {
  if (!delta) {
    return '';
  }
  return /^-?0+(\.0+)?$/.test(delta.bp) ? 'không đổi' : `${signedVi(delta.bp)} bp`;
}

/** VND Δ text for a tooltip: "+15", "không đổi", or "" if unknown. */
export function costDeltaText(delta: string | null): string {
  if (delta === null) {
    return '';
  }
  return /^-?0+(\.0+)?$/.test(delta) ? 'không đổi' : signedVi(delta);
}
