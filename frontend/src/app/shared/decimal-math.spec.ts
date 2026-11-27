import { compareDecimal, gapDelta, gapFromPoints, pointsFromGap, subtractDecimal, trimDecimal } from './decimal-math';

// Vectors shared with backend GapMathTest — both sides must give identical results.
describe('decimal-math (gap curve)', () => {
  it('pointsFromGap rounds HALF_UP to whole VND', () => {
    expect(pointsFromGap('25733', '2.25', 365)).toBe('579');
    expect(pointsFromGap('25733', '1.7', 7)).toBe('8');
    expect(pointsFromGap('25733', '1.9211', 91)).toBe('123');
    expect(pointsFromGap('25740', '2.27', 61)).toBe('98');
    expect(pointsFromGap('25740', '2.7', 365)).toBe('695');
    expect(pointsFromGap('25733', '-1.6', 1)).toBe('-1');
  });

  it('gapFromPoints rounds HALF_UP to 4 decimals', () => {
    expect(gapFromPoints('25733', '26', 21)).toBe('1.7561');
    expect(gapFromPoints('25733', '579', 365)).toBe('2.25');
    expect(gapFromPoints('25740', '695', 365)).toBe('2.7001');
  });

  it('gapDelta reports change, bp, relative % and alert at 30 bp', () => {
    expect(gapDelta('1.6', '1.6')).toEqual({ change: '0', bp: '0', relativePercent: '0', alert: false });
    expect(gapDelta('1.65', '1.6')).toEqual({ change: '0.05', bp: '5', relativePercent: '3.1', alert: false });
    expect(gapDelta('1.3', '1.6')).toEqual({ change: '-0.3', bp: '-30', relativePercent: '-18.8', alert: true });
    expect(gapDelta('0.5', '0')).toEqual({ change: '0.5', bp: '50', relativePercent: null, alert: true });
  });

  it('exact helpers', () => {
    expect(trimDecimal('2.0000')).toBe('2');
    expect(compareDecimal('25740', '25733.5')).toBe(1);
    expect(compareDecimal('1.10', '1.1')).toBe(0);
  });
});

describe('subtractDecimal', () => {
  it('subtracts exactly across scales and trims zeros', () => {
    expect(subtractDecimal('25755.500000', '25740')).toBe('15.5');
    expect(subtractDecimal('25740', '25755.5')).toBe('-15.5');
    expect(subtractDecimal('0.1', '0.3')).toBe('-0.2');
    expect(subtractDecimal('25745.000000', '25745')).toBe('0');
  });
});
