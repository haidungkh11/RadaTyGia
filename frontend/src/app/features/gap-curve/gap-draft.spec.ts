import { GapCurveDetail } from './gap-curve-api.service';
import { cellInvalid, displayInput, draftDelta, draftErrors, draftFrom, draftFromImport, editCell, emptyDraft, normalizeInput, recompute } from './gap-draft';

const effective: GapCurveDetail = {
  version: { id: 7, baseCurrency: 'USD', quoteCurrency: 'VND', dataDate: '2026-11-19', spotBuy: '25733.000000', spotSell: '25740.000000', createdTime: '', createdBy: 'admin' },
  previous: null,
  effective: true,
  rows: [
    { tenor: 'ON', days: 1, gapBuy: '1.6000', gapSell: '2.0000', pointBuy: '1', pointSell: '1', buyBasis: 'GAP', sellBasis: 'GAP', deltaBuy: null, deltaSell: null },
    { tenor: '1Y', days: 365, gapBuy: '2.2500', gapSell: '2.7000', pointBuy: '579', pointSell: '695', buyBasis: 'GAP', sellBasis: 'GAP', deltaBuy: null, deltaSell: null },
  ],
};

describe('gap draft', () => {
  it('normalizes Vietnamese decimal comma and displays it back', () => {
    expect(normalizeInput(' 1,7352 ')).toBe('1.7352');
    expect(displayInput('1.7352')).toBe('1,7352');
  });

  it('prefills from the effective session with trimmed values', () => {
    const d = draftFrom(effective);
    expect(d.spotBuy).toBe('25733');
    expect(d.rows[0]).toMatchObject({ tenor: 'ON', gapBuy: '1.6', pointBuy: '1' });
    expect(d.rows.length).toBe(10);
  });

  it('typing a gap derives the points; typing points derives the gap', () => {
    let d = draftFrom(effective);
    const y1 = d.rows.findIndex((r) => r.tenor === '1Y');
    d = editCell(d, y1, 'buy', 'gap', '2,3');
    expect(d.rows[y1]).toMatchObject({ gapBuy: '2.3', pointBuy: '592', buyBasis: 'GAP' });
    const w3 = d.rows.findIndex((r) => r.tenor === '3W');
    d = editCell({ ...d }, w3, 'buy', 'point', '26');
    expect(d.rows[w3]).toMatchObject({ pointBuy: '26', gapBuy: '1.7561', buyBasis: 'POINT' });
  });

  it('changing spot recomputes derived values only', () => {
    const d = recompute({ ...draftFrom(effective), spotBuy: '26000' });
    const y1 = d.rows.find((r) => r.tenor === '1Y')!;
    expect(y1.gapBuy).toBe('2.25');
    expect(y1.pointBuy).toBe('585');
  });

  it('delta vs effective and validation', () => {
    const d = editCell(draftFrom(effective), 9, 'buy', 'gap', '1.9');
    expect(draftDelta(d.rows[9], 'buy', effective)).toMatchObject({ bp: '-35', alert: true });
    expect(draftDelta(d.rows[0], 'buy', effective)).toMatchObject({ change: '0' });
    expect(cellInvalid(editCell(d, 0, 'buy', 'gap', '1.23456').rows[0], 'buy')).toBe(true);
    expect(draftErrors(emptyDraft()).length).toBeGreaterThan(0);
    expect(draftErrors(draftFrom(effective)).join(' ')).toContain('Kỳ hạn 1W');
  });

  it('import keeps basis and recomputes the other side', () => {
    const d = draftFromImport(
      { dataDate: '2026-11-25', spotBuy: '25733', spotSell: '25740', rows: [{ tenor: '1Y', gapBuy: null, gapSell: '2.7', pointBuy: '579', pointSell: null, buyBasis: 'POINT', sellBasis: 'GAP' }] },
      emptyDraft(),
    );
    const y1 = d.rows.find((r) => r.tenor === '1Y')!;
    expect(y1).toMatchObject({ gapBuy: '2.25', pointSell: '695', buyBasis: 'POINT' });
    expect(d.dataDate).toBe('2026-11-25');
  });
});
