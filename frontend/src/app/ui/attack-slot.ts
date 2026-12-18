import { ChangeDetectionStrategy, Component, input } from '@angular/core';
import { PercentPipe } from '@angular/common';
import { Stars } from './stars';

/** One war attack as the views show it. */
export interface Attack {
  readonly kind: 'used' | 'open' | 'missed';
  readonly stars: number;
  readonly destruction: number;
  /** Map position of the attacked base, when known. */
  readonly defenderPosition?: number | null;
}

/**
 * A war attack: its stars and destruction once used, "open" while it can still be used, "missed"
 * after the war ended without it.
 */
@Component({
  selector: 'app-attack-slot',
  imports: [PercentPipe, Stars],
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: { '[class]': '"slot is-" + attack().kind' },
  styles: `
    :host {
      display: inline-flex;
      align-items: center;
      gap: var(--space-1);
      min-height: 26px;
      padding: 3px 8px;
      border-radius: var(--radius-sm);
      background: var(--surface-2);
      font-size: var(--text-xs);
      font-weight: 700;
      white-space: nowrap;
    }
    .target {
      color: var(--muted);
      font-weight: 600;
    }
    :host(.is-open) {
      border: 1px dashed var(--field-border);
      background: transparent;
      color: var(--muted);
      font-weight: 600;
    }
    :host(.is-missed) {
      background: var(--bad-bg);
      color: var(--bad);
    }
  `,
  template: `
    @switch (attack().kind) {
      @case ('used') {
        @if (attack().defenderPosition; as position) {
          <span class="target" aria-hidden="true">→ {{ position }}</span
          >&ngsp;
          <span class="visually-hidden" i18n="@@war.attackTarget"
            >against position {{ position }}</span
          >&ngsp;
        }
        <app-stars [count]="attack().stars" />&ngsp;<span>{{
          attack().destruction / 100 | percent: '1.0-1'
        }}</span>
      }
      @case ('open') {
        <span i18n="@@war.attackOpen">open</span>
      }
      @default {
        <span i18n="@@war.attackMissed">missed</span>
      }
    }
  `,
})
export class AttackSlot {
  readonly attack = input.required<Attack>();
}
