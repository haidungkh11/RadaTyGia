/**
 * A precision-sensitive decimal value (e.g. an FX rate) exactly as received from the API.
 * Never convert to JavaScript `number` for authoritative calculations; display the string as-is
 * or format it with a decimal-safe approach.
 */
export type DecimalString = string & { readonly __brand: 'DecimalString' };

const DECIMAL_PATTERN = /^-?\d+(\.\d+)?$/;

export function isDecimalString(value: unknown): value is DecimalString {
  return typeof value === 'string' && DECIMAL_PATTERN.test(value);
}

/** Validates untrusted input (e.g. an API field) and brands it; throws on malformed values. */
export function toDecimalString(value: unknown): DecimalString {
  if (!isDecimalString(value)) {
    throw new TypeError('Expected a decimal string');
  }
  return value;
}

/**
 * Compares two non-negative plain decimal strings exactly (no floating point).
 * Returns -1, 0 or 1. Inputs must match /^\d+(\.\d+)?$/.
 */
export function compareDecimalStrings(a: string, b: string): number {
  const [ai, af = ''] = a.split('.');
  const [bi, bf = ''] = b.split('.');
  const aInt = ai.replace(/^0+(?=\d)/, '');
  const bInt = bi.replace(/^0+(?=\d)/, '');
  if (aInt.length !== bInt.length) {
    return aInt.length < bInt.length ? -1 : 1;
  }
  if (aInt !== bInt) {
    return aInt < bInt ? -1 : 1;
  }
  const width = Math.max(af.length, bf.length);
  const aFrac = af.padEnd(width, '0');
  const bFrac = bf.padEnd(width, '0');
  return aFrac === bFrac ? 0 : aFrac < bFrac ? -1 : 1;
}

/**
 * Formats a plain decimal string for Vietnamese display without converting to number:
 * thousands separator ".", decimal separator ",", trailing fractional zeros removed.
 * e.g. "25350.500000" → "25.350,5"; "1234567" → "1.234.567". Malformed input is returned unchanged.
 */
export function formatDecimalVi(value: string): string {
  if (!isDecimalString(value)) {
    return value;
  }
  const negative = value.startsWith('-');
  const [intPart, fracPart = ''] = (negative ? value.slice(1) : value).split('.');
  const grouped = intPart.replace(/^0+(?=\d)/, '').replace(/\B(?=(\d{3})+(?!\d))/g, '.');
  const frac = fracPart.replace(/0+$/, '');
  return (negative ? '-' : '') + grouped + (frac ? ',' + frac : '');
}

/** Formats an ISO calendar date "YYYY-MM-DD" as "DD/MM/YYYY" without time-zone conversion. */
export function formatIsoDateVi(value: string): string {
  const m = /^(\d{4})-(\d{2})-(\d{2})$/.exec(value);
  return m ? `${m[3]}/${m[2]}/${m[1]}` : value;
}
