import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  ElementRef,
  LOCALE_ID,
  afterRenderEffect,
  computed,
  inject,
  input,
  viewChild,
} from '@angular/core';
import { formatNumber } from '@angular/common';
import { ThemeService } from '../core/theme.service';

/** One series of a history chart: a value per label, `null` where there is none. */
export interface HistorySeries {
  readonly name: string;
  readonly values: readonly (number | null)[];
  /** Bars in gold for amounts, a line in the accent color for counts over time. */
  readonly kind: 'bar' | 'line';
  /** Series with the same stack are drawn on top of each other. */
  readonly stack?: string;
  /** Colours a result: green for good, red for bad, grey for neutral. */
  readonly tone?: 'good' | 'bad' | 'neutral';
}

type ECharts = import('echarts/core').ECharts;

/**
 * A long history, such as twelve months, drawn with Apache ECharts in the browser. The same
 * numbers are in a table for screen readers and for pages rendered on the server.
 */
@Component({
  selector: 'app-history-chart',
  changeDetection: ChangeDetectionStrategy.OnPush,
  styles: `
    figure {
      margin: 0;
    }
    .canvas {
      width: 100%;
      height: 260px;
    }
  `,
  template: `
    <figure>
      <div #canvas class="canvas" aria-hidden="true"></div>
      <div class="visually-hidden">
        <table>
          <caption>
            {{
              caption()
            }}
          </caption>
          <thead>
            <tr>
              <td></td>
              @for (series of series(); track series.name) {
                <th scope="col">{{ series.name }}</th>
              }
            </tr>
          </thead>
          <tbody>
            @for (row of rows(); track row.label) {
              <tr>
                <th scope="row">{{ row.label }}</th>
                @for (cell of row.cells; track $index) {
                  <td>{{ cell }}</td>
                }
              </tr>
            }
          </tbody>
        </table>
      </div>
    </figure>
  `,
})
export class HistoryChart {
  readonly labels = input.required<readonly string[]>();
  readonly series = input.required<readonly HistorySeries[]>();
  /** What the chart shows, for example "Clan Games points per event". */
  readonly caption = input.required<string>();

  private readonly locale = inject(LOCALE_ID);
  private readonly theme = inject(ThemeService);
  private readonly canvas = viewChild.required<ElementRef<HTMLElement>>('canvas');
  private chart: ECharts | null = null;

  protected readonly rows = computed(() =>
    this.labels().map((label, index) => ({
      label,
      cells: this.series().map((series) => {
        const value = series.values[index];
        return value === null ? '–' : formatNumber(value, this.locale);
      }),
    })),
  );

  constructor() {
    afterRenderEffect(() => {
      const option = this.option();
      this.theme.preference();
      void this.draw(option);
    });
    inject(DestroyRef).onDestroy(() => {
      this.chart?.dispose();
    });
  }

  private readonly option = computed(() => ({
    labels: [...this.labels()],
    series: this.series().map((series) => ({ ...series, values: [...series.values] })),
  }));

  /** Numbers in the visitor's language, like everywhere else on the page. */
  private number(value: unknown): string {
    return typeof value === 'number' ? formatNumber(value, this.locale) : '–';
  }

  private async draw(option: ReturnType<HistoryChart['option']>): Promise<void> {
    const element = this.canvas().nativeElement;
    if (typeof ResizeObserver === 'undefined' || element.clientWidth === 0) {
      return;
    }
    const echarts = await import('./echarts');
    const style = getComputedStyle(element);
    const color = (name: string) => style.getPropertyValue(name).trim();
    this.chart ??= echarts.init(element);
    this.chart.setOption(
      chartOption(option.labels, option.series, color, (value) => this.number(value)),
      {
        notMerge: true,
      },
    );
    echarts.observeSize(element, this.chart);
  }
}

const TONES = { good: '--ok', bad: '--bad', neutral: '--muted' } as const;

/**
 * The ECharts option of a history chart. `color` reads a design token such as `--gold`; `format`
 * writes a number in the visitor's language.
 */
export function chartOption(
  labels: readonly string[],
  series: readonly HistorySeries[],
  color: (token: string) => string,
  format: (value: unknown) => string,
) {
  return {
    animation: false,
    textStyle: { fontFamily: color('--font-body'), color: color('--muted') },
    grid: { left: 8, right: 8, top: 32, bottom: 8, containLabel: true },
    legend: { top: 0, textStyle: { color: color('--text') } },
    tooltip: { trigger: 'axis', valueFormatter: format },
    xAxis: {
      type: 'category',
      data: [...labels],
      axisLabel: { color: color('--muted') },
      axisLine: { lineStyle: { color: color('--border') } },
    },
    yAxis: {
      type: 'value',
      // Counts such as wars have no halves.
      minInterval: 1,
      axisLabel: { color: color('--muted'), formatter: (value: number) => format(value) },
      splitLine: { lineStyle: { color: color('--track') } },
    },
    series: series.map((entry) => ({
      name: entry.name,
      type: entry.kind,
      data: [...entry.values],
      stack: entry.stack,
      color: color(entry.tone ? TONES[entry.tone] : entry.kind === 'bar' ? '--gold' : '--accent'),
      barMaxWidth: 28,
      // Only a bar that stands alone gets the rounded top.
      itemStyle: entry.kind === 'bar' && !entry.stack ? { borderRadius: [6, 6, 2, 2] } : undefined,
    })),
  };
}
