import {
  compareDecimalStrings,
  formatDecimalVi,
  formatIsoDateVi,
  isDecimalString,
  toDecimalString,
} from './decimal-string';

describe('DecimalString', () => {
  it('accepts plain decimal strings and keeps full precision', () => {
    expect(toDecimalString('25000.123456789012345678')).toBe('25000.123456789012345678');
    expect(isDecimalString('1')).toBe(true);
  });

  it('rejects numbers, exponents and malformed values', () => {
    for (const bad of [25000.12, '1e5', '', ' 1', '1.', '.5', 'NaN', null, undefined]) {
      expect(isDecimalString(bad)).toBe(false);
    }
    expect(() => toDecimalString(1.5)).toThrow(TypeError);
  });
});

describe('decimal helpers', () => {
  it('compareDecimalStrings compares exactly without floating point', () => {
    expect(compareDecimalStrings('25350.5', '25350.50')).toBe(0);
    expect(compareDecimalStrings('25350.5', '25700')).toBe(-1);
    expect(compareDecimalStrings('100', '99.999999')).toBe(1);
    expect(compareDecimalStrings('0.1', '0.10000001')).toBe(-1);
    expect(compareDecimalStrings('007', '7')).toBe(0);
    // 0.1 + 0.2 style float pitfalls do not apply.
    expect(compareDecimalStrings('9007199254740993', '9007199254740992')).toBe(1);
  });

  it('formatDecimalVi groups thousands and trims zeros', () => {
    expect(formatDecimalVi('25350.500000')).toBe('25.350,5');
    expect(formatDecimalVi('1234567')).toBe('1.234.567');
    expect(formatDecimalVi('165.250000')).toBe('165,25');
    expect(formatDecimalVi('25360.000000')).toBe('25.360');
    expect(formatDecimalVi('0.000001')).toBe('0,000001');
    expect(formatDecimalVi('abc')).toBe('abc');
  });

  it('formatIsoDateVi does not shift dates by time zone', () => {
    expect(formatIsoDateVi('2026-11-25')).toBe('25/11/2026');
    expect(formatIsoDateVi('bad')).toBe('bad');
  });
});
