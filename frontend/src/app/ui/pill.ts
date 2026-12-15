import { ChangeDetectionStrategy, Component, input } from '@angular/core';

/**
 * Meaning of a pill: `ok` reached or won, `warn` still running, `bad` missed or lost, `info` a
 * neutral fact, `gold` a reward. The text always says the status; the color only supports it.
 */
export type PillTone = 'ok' | 'warn' | 'bad' | 'info' | 'gold';

/** A short status label. */
@Component({
  selector: 'app-pill',
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: { '[class]': '"pill pill-" + tone()' },
  styles: `
    :host {
      display: inline-flex;
      align-items: center;
      padding: 4px 10px;
      border-radius: var(--radius-pill);
      font-size: var(--text-xs);
      font-weight: 700;
      white-space: nowrap;
    }
    :host(.pill-ok) {
      color: var(--ok);
      background: var(--ok-bg);
    }
    :host(.pill-warn) {
      color: var(--warn);
      background: var(--warn-bg);
    }
    :host(.pill-bad) {
      color: var(--bad);
      background: var(--bad-bg);
    }
    :host(.pill-info) {
      color: var(--info);
      background: var(--info-bg);
    }
    :host(.pill-gold) {
      color: var(--on-gold);
      background: var(--gold);
    }
  `,
  template: `<ng-content />`,
})
export class Pill {
  readonly tone = input.required<PillTone>();
}
