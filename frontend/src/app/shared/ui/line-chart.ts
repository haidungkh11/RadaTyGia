import {
  ChangeDetectionStrategy,
  Component,
  computed,
  DestroyRef,
  effect,
  ElementRef,
  inject,
  input,
  viewChild,
} from '@angular/core';
import type { Chart, ChartConfiguration } from 'chart.js';

/** One line. `values` are for plotting only (null = no data, drawn as a gap); tooltips use `tooltip`. */
export interface LineSeries {
  label: string;
  color: string;
  values: (number | null)[];
  /** Optional per-point marker colour (e.g. red for an alert); null/undefined = series colour. */
  pointColors?: (string | null)[];
}

/** Berry preset-1 palette and typography. */
export const CHART_COLORS = {
  primary: '#2196f3',
  secondary: '#673ab7',
  danger: '#f44336',
  grid: '#eef2f6',
  text: '#697586',
} as const;

/** Y-axis label column width (px), enough for "27.600.000" or "-12,3456%". */
const Y_AXIS_WIDTH = 72;

let chartModule:Promise<typeof Chart> | undefined;

/** Loads Chart.js lazily (separate chunk) and registers only the pieces a line chart needs. */
function loadChart(): Promise<typeof Chart> {
  chartModule ??= import('chart.js').then((m) => {
    m.Chart.register(m.LineController, m.LineElement, m.PointElement, m.LinearScale, m.CategoryScale, m.Tooltip, m.Legend);
    m.Chart.defaults.font.family = "'Roboto', sans-serif";
    return m.Chart;
  });
  return chartModule;
}

/** Thin Chart.js line chart (Berry look). Rendering happens outside Angular templates on a canvas. */
@Component({
  selector: 'app-line-chart',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="position-relative" [style.height.px]="height()">
      <canvas #canvas role="img" [attr.aria-label]="ariaLabel()"></canvas>
    </div>
  `,
})
export class LineChart {
  readonly labels = input.required<string[]>();
  readonly series = input.required<LineSeries[]>();
  readonly ariaLabel = input.required<string>();
  readonly height = input(280);
  /** Tooltip title for a point index (e.g. the full date). */
  readonly tooltipTitle = input<(index: number) => string>((i) => this.labels()[i] ?? '');
  /** Tooltip line for (series, point); built from the original decimal strings. */
  readonly tooltipLabel = input.required<(seriesIndex: number, index: number) => string>();
  /** Y-axis tick text. */
  readonly yTick = input<(value: number) => string>((v) => String(v));

  private readonly canvas = viewChild.required<ElementRef<HTMLCanvasElement>>('canvas');
  private chart: Chart | undefined;
  private destroyed = false;

  private readonly config = computed((): ChartConfiguration<'line'> => {
    const title = this.tooltipTitle();
    const label = this.tooltipLabel();
    const yTick = this.yTick();
    return {
      type: 'line',
      data: {
        labels: this.labels(),
        datasets: this.series().map((s) => ({
          label: s.label,
          data: s.values,
          borderColor: s.color,
          backgroundColor: s.color,
          pointBackgroundColor: s.pointColors ? s.pointColors.map((c) => c ?? s.color) : s.color,
          pointBorderColor: s.pointColors ? s.pointColors.map((c) => c ?? s.color) : s.color,
          pointRadius: s.pointColors ? s.pointColors.map((c) => (c ? 5 : 3)) : 3,
          pointHoverRadius: 6,
          borderWidth: 2,
          tension: 0.25,
          spanGaps: false,
        })),
      },
      options: {
        responsive: true,
        maintainAspectRatio: false,
        animation: false,
        interaction: { mode: 'index', intersect: false },
        plugins: {
          legend: {
            position: 'top',
            align: 'end',
            labels: { usePointStyle: true, pointStyle: 'circle', boxWidth: 6, boxHeight: 6, padding: 16, color: CHART_COLORS.text },
          },
          tooltip: {
            filter: (item) => item.raw !== null && item.raw !== undefined,
            callbacks: {
              title: (items) => (items.length ? title(items[0].dataIndex) : ''),
              label: (item) => label(item.datasetIndex, item.dataIndex),
            },
          },
        },
        scales: {
          x: { grid: { display: false }, ticks: { color: CHART_COLORS.text, maxRotation: 0, autoSkipPadding: 12 } },
          y: {
            grid: { color: CHART_COLORS.grid },
            border: { display: false },
            // Fixed width so stacked charts sharing the date axis line up day by day.
            afterFit: (scale) => {
              scale.width = Y_AXIS_WIDTH;
            },
            ticks: { color: CHART_COLORS.text, callback: (v) => yTick(typeof v === 'number' ? v : Number(v)) },
          },
        },
      },
    };
  });

  constructor() {
    inject(DestroyRef).onDestroy(() => {
      this.destroyed = true;
      this.chart?.destroy();
      this.chart = undefined;
    });
    effect(() => {
      const config = this.config();
      const canvas = this.canvas().nativeElement;
      void this.render(canvas, config);
    });
  }

  private async render(canvas: HTMLCanvasElement, config: ChartConfiguration<'line'>): Promise<void> {
    const ChartCtor = await loadChart();
    if (this.destroyed) {
      return;
    }
    if (this.chart) {
      this.chart.data = config.data;
      this.chart.options = config.options ?? {};
      this.chart.update();
      return;
    }
    const context = canvas.getContext('2d');
    if (!context) {
      return; // no canvas support (e.g. test DOM): nothing to draw
    }
    this.chart = new ChartCtor(context, config);
  }
}
