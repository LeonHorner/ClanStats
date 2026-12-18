import {
  ChangeDetectionStrategy,
  Component,
  LOCALE_ID,
  computed,
  inject,
  input,
} from '@angular/core';
import { formatNumber } from '@angular/common';

/** One bar: a labeled value, or `null` for a period that has not happened yet. */
export interface Bar {
  readonly label: string;
  readonly value: number | null;
  /** Marks the bar of the running period, for example today. */
  readonly current?: boolean;
}

/**
 * Simple gold bars for a few periods, such as the days of a Clan Games event. The numbers are
 * written above the bars and repeated in a table for screen readers. Long histories use ECharts.
 */
@Component({
  selector: 'app-bar-chart',
  changeDetection: ChangeDetectionStrategy.OnPush,
  styles: `
    figure {
      margin: 0;
    }
    .bars {
      display: flex;
      align-items: flex-end;
      gap: var(--space-2);
      height: 158px;
    }
    .column {
      display: flex;
      flex: 1;
      flex-direction: column;
      align-items: center;
      justify-content: flex-end;
      gap: var(--space-1);
      min-width: 0;
      height: 100%;
    }
    .bar {
      width: 100%;
      max-width: 44px;
      border-radius: 8px 8px 4px 4px;
      background: var(--gold);
      box-shadow: inset 0 3px 0 rgb(255 255 255 / 35%);
    }
    .bar.empty {
      height: 4px;
      background: var(--track);
      box-shadow: none;
    }
    .value {
      font-size: var(--text-xs);
      font-weight: 700;
      white-space: nowrap;
    }
    .label {
      color: var(--muted);
      font-size: var(--text-xs);
      white-space: nowrap;
    }
    .label.current {
      color: var(--text);
      font-weight: 700;
    }
  `,
  template: `
    <figure>
      <div class="bars" aria-hidden="true">
        @for (bar of shown(); track bar.label) {
          <div class="column">
            <span class="value">{{ bar.text }}</span>
            @if (bar.height === null) {
              <div class="bar empty"></div>
            } @else {
              <div class="bar" [style.height.px]="bar.height"></div>
            }
            <span class="label" [class.current]="bar.current">{{ bar.label }}</span>
          </div>
        }
      </div>
      <div class="visually-hidden">
        <table>
          <caption>
            {{
              caption()
            }}
          </caption>
          <tbody>
            @for (bar of shown(); track bar.label) {
              <tr>
                <th scope="row">{{ bar.label }}</th>
                <td>{{ bar.value === null ? notYet : bar.text }}</td>
              </tr>
            }
          </tbody>
        </table>
      </div>
    </figure>
  `,
})
export class BarChart {
  readonly bars = input.required<readonly Bar[]>();
  /** What the chart shows, for example "Clan Games points per day". */
  readonly caption = input.required<string>();

  protected readonly notYet = $localize`:@@chart.notYet:not yet`;
  private readonly locale = inject(LOCALE_ID);

  protected readonly shown = computed(() => {
    const bars = this.bars();
    const max = Math.max(0, ...bars.map((bar) => bar.value ?? 0));
    return bars.map((bar) => ({
      ...bar,
      text: bar.value === null ? '–' : formatNumber(bar.value, this.locale),
      height:
        bar.value === null ? null : max > 0 ? Math.max(6, Math.round((bar.value / max) * 110)) : 6,
      current: bar.current ?? false,
    }));
  });
}
