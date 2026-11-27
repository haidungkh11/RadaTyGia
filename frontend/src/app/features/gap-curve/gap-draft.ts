import { gapDelta, GapDelta, gapFromPoints, pointsFromGap } from '../../shared/decimal-math';
import { Basis, GapCurveDetail, GapRowInput } from './gap-curve-api.service';

/** The 10 fixed tenors (mirrors backend `Tenor`). */
export const TENORS: readonly { tenor: string; days: number }[] = [
  { tenor: 'ON', days: 1 },
  { tenor: '1W', days: 7 },
  { tenor: '2W', days: 14 },
  { tenor: '3W', days: 21 },
  { tenor: '1M', days: 30 },
  { tenor: '2M', days: 61 },
  { tenor: '3M', days: 91 },
  { tenor: '6M', days: 182 },
  { tenor: '9M', days: 273 },
  { tenor: '1Y', days: 365 },
];

export const GAP_PATTERN = /^-?\d{1,3}(\.\d{1,4})?$/;
export const POINT_PATTERN = /^-?\d{1,12}$/;
export const SPOT_PATTERN = /^\d{1,13}(\.\d{1,6})?$/;

export type Side = 'buy' | 'sell';

/** Editable values are canonical strings with "." (what the user typed, normalized) or "" when empty. */
export interface DraftRow {
  tenor: string;
  days: number;
  gapBuy: string;
  gapSell: string;
  pointBuy: string;
  pointSell: string;
  buyBasis: Basis;
  sellBasis: Basis;
}

export interface Draft {
  dataDate: string;
  spotBuy: string;
  spotSell: string;
  rows: DraftRow[];
}

/** User input → canonical: trims, drops spaces, "," → "." (no thousands separators allowed). */
export function normalizeInput(raw: string): string {
  return raw.trim().replace(/[\s\u00A0]/g, '').replace(',', '.');
}

/** Canonical → shown in inputs (Vietnamese decimal comma). */
export function displayInput(value: string): string {
  return value.replace('.', ',');
}

export function todayIso(): string {
  const d = new Date();
  const pad = (n: number) => String(n).padStart(2, '0');
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`;
}

export function emptyDraft(): Draft {
  return {
    dataDate: todayIso(),
    spotBuy: '',
    spotSell: '',
    rows: TENORS.map((t) => ({ ...t, gapBuy: '', gapSell: '', pointBuy: '', pointSell: '', buyBasis: 'GAP', sellBasis: 'GAP' })),
  };
}

/** Draft prefilled from the effective session (today's date, same spot and rows). */
export function draftFrom(detail: GapCurveDetail | null): Draft {
  if (!detail) {
    return emptyDraft();
  }
  const byTenor = new Map(detail.rows.map((r) => [r.tenor, r]));
  return {
    dataDate: todayIso(),
    spotBuy: trim(detail.version.spotBuy),
    spotSell: trim(detail.version.spotSell),
    rows: TENORS.map((t) => {
      const r = byTenor.get(t.tenor);
      return r
        ? { ...t, gapBuy: trim(r.gapBuy), gapSell: trim(r.gapSell), pointBuy: r.pointBuy, pointSell: r.pointSell, buyBasis: r.buyBasis, sellBasis: r.sellBasis }
        : { ...t, gapBuy: '', gapSell: '', pointBuy: '', pointSell: '', buyBasis: 'GAP', sellBasis: 'GAP' };
    }),
  };
}

/** Draft from an imported file (values as parsed; the non-basis side gets recomputed). */
export function draftFromImport(
  imported: { dataDate: string | null; spotBuy: string | null; spotSell: string | null; rows: GapRowInput[] },
  fallback: Draft,
): Draft {
  const byTenor = new Map(imported.rows.map((r) => [r.tenor, r]));
  return recompute({
    dataDate: imported.dataDate ?? fallback.dataDate,
    spotBuy: imported.spotBuy ?? fallback.spotBuy,
    spotSell: imported.spotSell ?? fallback.spotSell,
    rows: TENORS.map((t) => {
      const r = byTenor.get(t.tenor);
      return {
        ...t,
        gapBuy: r?.gapBuy ?? '',
        gapSell: r?.gapSell ?? '',
        pointBuy: r?.pointBuy ?? '',
        pointSell: r?.pointSell ?? '',
        buyBasis: r?.buyBasis ?? 'GAP',
        sellBasis: r?.sellBasis ?? 'GAP',
      };
    }),
  });
}

function trim(v: string): string {
  return v.includes('.') ? v.replace(/0+$/, '').replace(/\.$/, '') : v;
}

/** Fills the non-entered value of every side from spot (left as-is when inputs are invalid). */
export function recompute(draft: Draft): Draft {
  return { ...draft, rows: draft.rows.map((r) => recomputeRow(r, draft.spotBuy, draft.spotSell)) };
}

export function recomputeRow(row: DraftRow, spotBuy: string, spotSell: string): DraftRow {
  const buy = derive(row.buyBasis, row.gapBuy, row.pointBuy, spotBuy, row.days);
  const sell = derive(row.sellBasis, row.gapSell, row.pointSell, spotSell, row.days);
  return { ...row, gapBuy: buy.gap, pointBuy: buy.point, gapSell: sell.gap, pointSell: sell.point };
}

function derive(basis: Basis, gap: string, point: string, spot: string, days: number): { gap: string; point: string } {
  if (!SPOT_PATTERN.test(spot) || /^0+(\.0+)?$/.test(spot)) {
    return { gap, point };
  }
  if (basis === 'GAP') {
    return GAP_PATTERN.test(gap) ? { gap, point: pointsFromGap(spot, gap, days) } : { gap, point: '' };
  }
  return POINT_PATTERN.test(point) ? { gap: gapFromPoints(spot, point, days), point } : { gap: '', point };
}

/** Applies a user edit to one cell and recomputes that row. */
export function editCell(draft: Draft, index: number, side: Side, kind: 'gap' | 'point', raw: string): Draft {
  const value = normalizeInput(raw);
  const rows = draft.rows.map((r, i) => {
    if (i !== index) {
      return r;
    }
    const next: DraftRow =
      side === 'buy'
        ? kind === 'gap'
          ? { ...r, gapBuy: value, buyBasis: 'GAP' }
          : { ...r, pointBuy: value, buyBasis: 'POINT' }
        : kind === 'gap'
          ? { ...r, gapSell: value, sellBasis: 'GAP' }
          : { ...r, pointSell: value, sellBasis: 'POINT' };
    return recomputeRow(next, draft.spotBuy, draft.spotSell);
  });
  return { ...draft, rows };
}

export function cellInvalid(row: DraftRow, side: Side): boolean {
  const basis = side === 'buy' ? row.buyBasis : row.sellBasis;
  const gap = side === 'buy' ? row.gapBuy : row.gapSell;
  const point = side === 'buy' ? row.pointBuy : row.pointSell;
  return basis === 'GAP' ? !GAP_PATTERN.test(gap) : !POINT_PATTERN.test(point);
}

/** True when the spot of a side is not a usable positive decimal (points cannot be derived). */
export function spotUnusable(spot: string): boolean {
  return !SPOT_PATTERN.test(spot) || /^0+(\.0+)?$/.test(spot);
}

/** Problems that block "Cập nhật" (messages in Vietnamese). */
export function draftErrors(draft: Draft): string[] {
  const errors: string[] = [];
  if (!/^\d{4}-\d{2}-\d{2}$/.test(draft.dataDate)) {
    errors.push('Chọn ngày dữ liệu.');
  }
  const missing = [draft.spotBuy === '' ? 'Spot mua' : null, draft.spotSell === '' ? 'Spot bán' : null].filter(Boolean);
  if (missing.length > 0) {
    errors.push(`Chưa nhập ${missing.join(' và ')} (VND cho 1 USD, ô phía trên bảng) — cần spot để tính điểm.`);
  } else if (!SPOT_PATTERN.test(draft.spotBuy) || !SPOT_PATTERN.test(draft.spotSell)) {
    errors.push('Spot mua / bán phải là số dương, dùng dấu phẩy hoặc chấm thập phân, tối đa 6 chữ số lẻ, không dùng dấu phân cách hàng nghìn.');
  }
  const bad = draft.rows.filter((r) => cellInvalid(r, 'buy') || cellInvalid(r, 'sell')).map((r) => r.tenor);
  if (bad.length > 0) {
    errors.push(`Kỳ hạn ${bad.join(', ')}: cần gap (tối đa 4 số lẻ) hoặc điểm (số nguyên) hợp lệ.`);
  }
  return errors;
}

/** Δ of the draft vs the effective session, per tenor and side (null when not comparable). */
export function draftDelta(row: DraftRow, side: Side, effective: GapCurveDetail | null): GapDelta | null {
  const prev = effective?.rows.find((r) => r.tenor === row.tenor);
  const gap = side === 'buy' ? row.gapBuy : row.gapSell;
  if (!prev || !GAP_PATTERN.test(gap)) {
    return null;
  }
  return gapDelta(gap, side === 'buy' ? prev.gapBuy : prev.gapSell);
}

export function toRequestRows(draft: Draft): GapRowInput[] {
  return draft.rows.map((r) => ({
    tenor: r.tenor,
    gapBuy: r.gapBuy || null,
    gapSell: r.gapSell || null,
    pointBuy: r.pointBuy || null,
    pointSell: r.pointSell || null,
    buyBasis: r.buyBasis,
    sellBasis: r.sellBasis,
  }));
}
