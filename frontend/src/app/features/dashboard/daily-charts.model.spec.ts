import { CostPrice } from '../cost-prices/cost-price-api.service';
import { GapSeriesPoint } from '../gap-curve/gap-curve-api.service';
import {
  costDeltaText,
  costPriceDays,
  datesEnding,
  gapDays,
  gapDeltaText,
  localTodayIso,
  previousDate,
  shortDateLabel,
} from './daily-charts.model';

function cost(dataDate: string, buy: string, sell: string): CostPrice {
  return {
    id: 1,
    baseCurrency: 'USD',
    quoteCurrency: 'VND',
    dataDate,
    bankBuyPrice: buy as CostPrice['bankBuyPrice'],
    bankSellPrice: sell as CostPrice['bankSellPrice'],
    createdTime: '',
    createdBy: '',
    modifiedTime: '',
    modifiedBy: '',
    version: 0,
  };
}

function gap(dataDate: string, gapBuy: string, bp: string | null, alert = false): GapSeriesPoint {
  const delta = bp === null ? null : { change: '0', bp, relativePercent: null, alert };
  return {
    dataDate,
    versionId: 1,
    spotBuy: '25745.000000',
    spotSell: '25755.000000',
    gapBuy,
    gapSell: '2.7000',
    pointBuy: '48',
    pointSell: '57',
    deltaBuy: delta,
    deltaSell: delta,
  };
}

describe('daily-charts.model', () => {
  it('lists consecutive calendar dates across month and year ends without time-zone shifts', () => {
    expect(datesEnding('2027-01-02', 4)).toEqual(['2026-12-30', '2026-12-31', '2027-01-01', '2027-01-02']);
    expect(datesEnding('2028-03-01', 2)).toEqual(['2028-02-29', '2028-03-01']);
    expect(datesEnding('2026-11-26', 30)).toHaveLength(30);
    expect(previousDate('2026-11-01')).toBe('2026-10-31');
  });

  it('formats local today and short labels', () => {
    expect(localTodayIso(new Date(2026, 10, 6, 23, 59))).toBe('2026-11-06');
    expect(shortDateLabel('2026-11-06')).toBe('06/11');
  });

  it('keeps missing cost-price days empty and computes Δ vs the previous record, including one before the range', () => {
    const days = costPriceDays(
      ['2026-11-24', '2026-11-25', '2026-11-26'],
      [cost('2026-11-24', '25740', '25750'), cost('2026-11-26', '25755.5', '25750')],
      cost('2026-11-20', '25700', '25760'),
    );
    expect(days[0]).toMatchObject({ deltaBuy: '40', deltaSell: '-10' });
    expect(days[1]).toEqual({ date: '2026-11-25', row: null, deltaBuy: null, deltaSell: null });
    expect(days[2]).toMatchObject({ deltaBuy: '15.5', deltaSell: '0' });
  });

  it('has no Δ for the first record ever', () => {
    const days = costPriceDays(['2026-11-25'], [cost('2026-11-25', '25740', '25750')], null);
    expect(days[0].deltaBuy).toBeNull();
    expect(costDeltaText(days[0].deltaBuy)).toBe('');
  });

  it('maps gap points onto the date axis', () => {
    const days = gapDays(['2026-11-25', '2026-11-26'], [gap('2026-11-26', '2.2500', '25')]);
    expect(days[0].point).toBeNull();
    expect(days[1].point?.gapBuy).toBe('2.2500');
  });

  it('formats Δ texts in vi-VN', () => {
    expect(costDeltaText('15.5')).toBe('+15,5');
    expect(costDeltaText('-1250')).toBe('-1.250');
    expect(costDeltaText('0')).toBe('không đổi');
    expect(gapDeltaText(gap('2026-11-26', '2.5', '25').deltaBuy)).toBe('+25 bp');
    expect(gapDeltaText(gap('2026-11-26', '2.5', '-49.39').deltaBuy)).toBe('-49,39 bp');
    expect(gapDeltaText(gap('2026-11-26', '2.5', '0').deltaBuy)).toBe('không đổi');
    expect(gapDeltaText(null)).toBe('');
  });
});
