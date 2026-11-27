/**
 * Exact decimal arithmetic on plain decimal strings using BigInt (no floating point).
 * Used for previews/deltas in the UI; the backend recomputes authoritative values with BigDecimal
 * (gapcurve.service.GapMath) using the same HALF_UP rounding — keep both in sync.
 */
interface Dec {
  /** Unscaled value. */
  v: bigint;
  /** Number of fraction digits. */
  s: number;
}

const DECIMAL = /^-?\d+(\.\d+)?$/;

export function isPlainDecimal(value: string | null | undefined): value is string {
  return typeof value === 'string' && DECIMAL.test(value);
}

function parse(value: string): Dec {
  if (!DECIMAL.test(value)) {
    throw new TypeError(`Not a plain decimal: ${value}`);
  }
  const negative = value.startsWith('-');
  const [i, f = ''] = (negative ? value.slice(1) : value).split('.');
  const v = BigInt(i + f);
  return { v: negative ? -v : v, s: f.length };
}

function pow10(n: number): bigint {
  return 10n ** BigInt(n);
}

function toPlain(d: Dec): string {
  const negative = d.v < 0n;
  const digits = (negative ? -d.v : d.v).toString().padStart(d.s + 1, '0');
  const int = digits.slice(0, digits.length - d.s);
  const frac = digits.slice(digits.length - d.s);
  const out = d.s > 0 ? `${int}.${frac}` : int;
  return negative && d.v !== 0n ? `-${out}` : out;
}

/** Integer division rounded HALF_UP (away from zero on .5), like Java RoundingMode.HALF_UP. */
function divHalfUp(n: bigint, d: bigint): bigint {
  const negative = n < 0n !== d < 0n;
  const an = n < 0n ? -n : n;
  const ad = d < 0n ? -d : d;
  let q = an / ad;
  if ((an % ad) * 2n >= ad) {
    q += 1n;
  }
  return negative ? -q : q;
}

/** a × b × … / divisor, rounded HALF_UP to `scale` fraction digits. */
function mulDiv(factors: string[], divisors: string[], scale: number): string {
  const num = factors.map(parse).reduce((a, b) => ({ v: a.v * b.v, s: a.s + b.s }), { v: 1n, s: 0 });
  const den = divisors.map(parse).reduce((a, b) => ({ v: a.v * b.v, s: a.s + b.s }), { v: 1n, s: 0 });
  if (den.v === 0n) {
    throw new RangeError('Division by zero');
  }
  // value = (num.v / 10^num.s) / (den.v / 10^den.s); result unscaled = value × 10^scale.
  const shift = scale + den.s - num.s;
  const n = shift >= 0 ? num.v * pow10(shift) : num.v;
  const d = shift >= 0 ? den.v : den.v * pow10(-shift);
  return toPlain({ v: divHalfUp(n, d), s: scale });
}

/** Strips trailing fraction zeros: "1.7500" → "1.75", "2.0000" → "2", "-0" → "0". */
export function trimDecimal(value: string): string {
  const out = value.includes('.') ? value.replace(/0+$/, '').replace(/\.$/, '') : value;
  return out === '-0' ? '0' : out;
}

/** points = spot × gap / 100 × days / 365, HALF_UP to whole VND. */
export function pointsFromGap(spot: string, gapPercent: string, days: number): string {
  return trimDecimal(mulDiv([spot, gapPercent, String(days)], ['100', '365'], 0));
}

/** gap = points × 365 × 100 / (spot × days), HALF_UP to 4 decimals (%/year). */
export function gapFromPoints(spot: string, points: string, days: number): string {
  return trimDecimal(mulDiv([points, '365', '100'], [spot, String(days)], 4));
}

export interface GapDelta {
  /** Change in %/year, e.g. "0.05" or "-0.1". */
  change: string;
  /** Change in basis points, e.g. "5". */
  bp: string;
  /** Relative change in %, 1 decimal; null if the previous gap was 0. */
  relativePercent: string | null;
  /** |bp| ≥ 30. */
  alert: boolean;
}

export const ALERT_BP = 30n;

/** Δ of a gap versus its previous value (same rules as GapMath.delta). */
export function gapDelta(current: string, previous: string): GapDelta {
  const a = parse(current);
  const b = parse(previous);
  const s = Math.max(a.s, b.s);
  const diff = a.v * pow10(s - a.s) - b.v * pow10(s - b.s);
  const change = toPlain({ v: diff, s });
  const bp = toPlain({ v: diff * 100n, s }); // ×100 exactly
  const absBp = diff * 100n < 0n ? -(diff * 100n) : diff * 100n;
  const prevAbs = b.v < 0n ? -b.v : b.v;
  const relativePercent =
    b.v === 0n ? null : trimDecimal(mulDiv([toPlain({ v: diff, s }), '100'], [toPlain({ v: prevAbs, s: b.s })], 1));
  return {
    change: trimDecimal(change),
    bp: trimDecimal(bp),
    relativePercent: relativePercent === null ? null : relativePercent,
    alert: absBp >= ALERT_BP * pow10(s),
  };
}

/** Exact a − b of two plain decimals, trailing fraction zeros trimmed: ("25755.5", "25740") → "15.5". */
export function subtractDecimal(a: string, b: string): string {
  const x = parse(a);
  const y = parse(b);
  const s = Math.max(x.s, y.s);
  return trimDecimal(toPlain({ v: x.v * pow10(s - x.s) - y.v * pow10(s - y.s), s }));
}

/** Exact comparison of two plain decimals: -1, 0, 1. */
export function compareDecimal(a: string, b: string): number {
  const x = parse(a);
  const y = parse(b);
  const s = Math.max(x.s, y.s);
  const l = x.v * pow10(s - x.s);
  const r = y.v * pow10(s - y.s);
  return l === r ? 0 : l < r ? -1 : 1;
}
