import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';

/** Progress toward a target, in gold. The value is always also written out next to the bar. */
@Component({
  selector: 'app-progress-bar',
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: {
    role: 'progressbar',
    '[attr.aria-label]': 'label()',
    '[attr.aria-valuenow]': 'value()',
    'aria-valuemin': '0',
    '[attr.aria-valuemax]': 'max()',
    '[class.small]': 'small()',
  },
  styles: `
    :host {
      display: block;
      height: 16px;
      overflow: hidden;
      border-radius: var(--radius-pill);
      background: var(--track);
    }
    :host(.small) {
      height: 8px;
    }
    .fill {
      height: 100%;
      border-radius: var(--radius-pill);
      background: var(--gold);
      box-shadow:
        inset 0 3px 0 rgb(255 255 255 / 45%),
        inset 0 -3px 0 rgb(0 0 0 / 12%);
    }
    :host(.small) .fill {
      box-shadow: none;
    }
  `,
  template: `<div class="fill" [style.width.%]="percent()"></div>`,
})
export class ProgressBar {
  readonly value = input.required<number>();
  readonly max = input.required<number>();
  /** Says what the bar measures, for screen readers. */
  readonly label = input.required<string>();
  readonly small = input(false);

  protected readonly percent = computed(() => {
    const max = this.max();
    return max > 0 ? Math.min(100, Math.max(0, (this.value() / max) * 100)) : 0;
  });
}
