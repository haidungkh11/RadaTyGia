import { NgTemplateOutlet } from '@angular/common';
import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { toObservable, toSignal } from '@angular/core/rxjs-interop';
import { forkJoin, map, Observable, of, switchMap } from 'rxjs';

import { AuthService } from '../../core/auth/auth.service';
import { formatDecimalVi, formatIsoDateVi } from '../../shared/decimal-string';
import { CHART_COLORS, LineChart, LineSeries } from '../../shared/ui/line-chart';
import { CostPriceApiService } from '../cost-prices/cost-price-api.service';
import { TENORS } from '../gap-curve/gap-draft';
import { GapCurveApiService, GapSeriesPoint } from '../gap-curve/gap-curve-api.service';
import {
  costDeltaText,
  CostPriceDay,
  costPriceDays,
  datesEnding,
  GapDay,
  gapDays,
  gapDeltaText,
  localTodayIso,
  plotValue,
  previousDate,
  RANGE_OPTIONS,
  RangeDays,
  shortDateLabel,
} from './daily-charts.model';
import { Loadable, loadable, valueOf } from './loadable';

const DEFAULT_CURRENCY = 'USD';
const DEFAULT_TENOR = '1M';
const VND_TICK = new Intl.NumberFormat('vi-VN', { maximumFractionDigits: 0 });
const GAP_TICK = new Intl.NumberFormat('vi-VN', { maximumFractionDigits: 4 });

interface ChartView<D> {
  days: D[];
  series: LineSeries[];
  tooltipLabel: (seriesIndex: number, index: number) => string;
}

/**
 * "Biến động theo ngày": cost price (top) and USD/VND gap of one tenor (bottom) on the same calendar-day axis.
 * Each chart is shown only with its view permission. Days without data stay empty (never 0, never interpolated).
 */
@Component({
  selector: 'app-daily-charts',
  imports: [LineChart, NgTemplateOutlet],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './daily-charts.html',
})
export class DailyCharts {
  private readonly auth = inject(AuthService);
  private readonly costApi = inject(CostPriceApiService);
  private readonly gapApi = inject(GapCurveApiService);

  protected readonly canCost = this.auth.can('COST_PRICE_VIEW');
  protected readonly canGap = this.auth.can('GAP_CURVE_VIEW');
  protected readonly ranges = RANGE_OPTIONS;
  protected readonly tenors = TENORS;

  private readonly today = localTodayIso(new Date());
  protected readonly range = signal<RangeDays>(30);
  protected readonly dates = computed(() => datesEnding(this.today, this.range()));
  protected readonly labels = computed(() => this.dates().map(shortDateLabel));
  protected readonly tooltipTitle = computed(() => {
    const dates = this.dates();
    return (i: number) => formatIsoDateVi(dates[i] ?? '');
  });

  // ------------------------------------------------------------ cost price

  protected readonly currencies = toSignal(
    this.canCost ? loadable(this.costApi.currencies()) : of<Loadable<string[]> | null>(null),
    { initialValue: null },
  );
  protected readonly currencyList = computed(() => valueOf(this.currencies()) ?? []);
  private readonly pickedCurrency = signal<string | null>(null);
  protected readonly currency = computed(() => {
    const list = this.currencyList();
    const picked = this.pickedCurrency();
    if (picked && list.includes(picked)) {
      return picked;
    }
    return list.includes(DEFAULT_CURRENCY) ? DEFAULT_CURRENCY : (list[0] ?? null);
  });

  private readonly costState = toSignal(
    toObservable(computed(() => ({ currency: this.currency(), dates: this.dates() }))).pipe(
      switchMap(({ currency, dates }) => (currency ? loadable(this.loadCost(currency, dates)) : of(null))),
    ),
    { initialValue: null },
  );
  protected readonly costStatus = computed(() => this.costState()?.status ?? 'loading');
  protected readonly costView = computed((): ChartView<CostPriceDay> | null => {
    const days = valueOf(this.costState());
    if (!days || !days.some((d) => d.row)) {
      return null;
    }
    const currency = this.currency() ?? '';
    return {
      days,
      series: [
        { label: 'NH mua', color: CHART_COLORS.primary, values: days.map((d) => (d.row ? plotValue(d.row.bankBuyPrice) : null)) },
        { label: 'NH bán', color: CHART_COLORS.secondary, values: days.map((d) => (d.row ? plotValue(d.row.bankSellPrice) : null)) },
      ],
      tooltipLabel: (s, i) => {
        const d = days[i];
        if (!d?.row) {
          return '';
        }
        const buy = s === 0;
        const delta = costDeltaText(buy ? d.deltaBuy : d.deltaSell);
        const price = formatDecimalVi(buy ? d.row.bankBuyPrice : d.row.bankSellPrice);
        return `${buy ? 'NH mua' : 'NH bán'}: ${price} VND/${currency}${delta ? ` (${delta})` : ''}`;
      },
    };
  });
  protected readonly costLatest = computed(() => {
    const days = this.costView()?.days ?? [];
    const last = [...days].reverse().find((d) => d.row);
    return last?.row ? { date: last.date, row: last.row } : null;
  });

  // ------------------------------------------------------------ gap curve

  protected readonly tenor = signal(DEFAULT_TENOR);
  private readonly gapState = toSignal(
    toObservable(computed(() => ({ tenor: this.tenor(), dates: this.dates() }))).pipe(
      switchMap(({ tenor, dates }) =>
        this.canGap
          ? loadable(this.gapApi.series(tenor, dates[0], dates[dates.length - 1]).pipe(map((s) => gapDays(dates, s.points))))
          : of(null),
      ),
    ),
    { initialValue: null },
  );
  protected readonly gapStatus = computed(() => this.gapState()?.status ?? 'loading');
  protected readonly gapView = computed((): ChartView<GapDay> | null => {
    const days = valueOf(this.gapState());
    if (!days || !days.some((d) => d.point)) {
      return null;
    }
    const alertColors = (side: 'deltaBuy' | 'deltaSell') =>
      days.map((d) => (d.point?.[side]?.alert ? CHART_COLORS.danger : null));
    return {
      days,
      series: [
        {
          label: 'Gap mua',
          color: CHART_COLORS.primary,
          values: days.map((d) => (d.point ? plotValue(d.point.gapBuy) : null)),
          pointColors: alertColors('deltaBuy'),
        },
        {
          label: 'Gap bán',
          color: CHART_COLORS.secondary,
          values: days.map((d) => (d.point ? plotValue(d.point.gapSell) : null)),
          pointColors: alertColors('deltaSell'),
        },
      ],
      tooltipLabel: (s, i) => {
        const p = days[i]?.point;
        return p ? gapTooltip(p, s === 0) : '';
      },
    };
  });
  protected readonly gapLatest = computed(() => {
    const days = this.gapView()?.days ?? [];
    return [...days].reverse().find((d) => d.point)?.point ?? null;
  });

  protected readonly vndTick = (v: number) => VND_TICK.format(v);
  protected readonly gapTick = (v: number) => `${GAP_TICK.format(v)}%`;
  protected readonly format = formatDecimalVi;
  protected readonly formatDate = formatIsoDateVi;

  protected selectCurrency(event: Event): void {
    this.pickedCurrency.set((event.target as HTMLSelectElement).value);
  }

  protected selectTenor(event: Event): void {
    this.tenor.set((event.target as HTMLSelectElement).value);
  }

  /** Records in the range plus the last record before it (for the first point's Δ). 90 days ≤ 100 rows. */
  private loadCost(currency: string, dates: string[]): Observable<CostPriceDay[]> {
    const from = dates[0];
    const to = dates[dates.length - 1];
    return forkJoin({
      rows: this.costApi.search({ baseCurrency: currency, from, to, page: 0, size: 100 }),
      before: this.costApi.search({ baseCurrency: currency, to: previousDate(from), page: 0, size: 1 }),
    }).pipe(map(({ rows, before }) => costPriceDays(dates, rows.items, before.items[0] ?? null)));
  }
}

function gapTooltip(p: GapSeriesPoint, buy: boolean): string {
  const gap = formatDecimalVi(buy ? p.gapBuy : p.gapSell);
  const points = formatDecimalVi(buy ? p.pointBuy : p.pointSell);
  const delta = buy ? p.deltaBuy : p.deltaSell;
  const text = gapDeltaText(delta);
  const alert = delta?.alert ? ' ⚠ ≥ 30 bp' : '';
  return `${buy ? 'Gap mua' : 'Gap bán'}: ${gap} %/năm · ${points} điểm${text ? ` (${text}${alert})` : ''}`;
}
