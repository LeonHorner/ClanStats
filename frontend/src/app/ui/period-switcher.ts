import { ChangeDetectionStrategy, Component, input } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Icon } from './icon';

/**
 * Steps between periods of the same kind (Clan Games events, wars, seasons, weekends) with the
 * period in the middle. Each period has its own URL, so the arrows are links.
 */
@Component({
  selector: 'app-period-switcher',
  imports: [RouterLink, Icon],
  changeDetection: ChangeDetectionStrategy.OnPush,
  styles: `
    :host {
      display: flex;
      align-items: center;
      gap: var(--space-3);
      width: 100%;
    }
    .middle {
      display: flex;
      flex: 1;
      flex-direction: column;
      align-items: center;
      min-width: 0;
      text-align: center;
    }
    .icon-btn[aria-disabled='true'] {
      color: var(--muted);
      opacity: 0.5;
    }
  `,
  template: `
    @if (previous(); as link) {
      <a class="icon-btn" [routerLink]="link" [attr.aria-label]="previousLabel()">
        <app-icon name="back" />
      </a>
    } @else {
      <span class="icon-btn" aria-disabled="true"><app-icon name="back" /></span>
    }
    <div class="middle">
      <h2 class="h2" [id]="headingId()">{{ label() }}</h2>
      <span class="meta">{{ detail() }}<ng-content /></span>
    </div>
    @if (next(); as link) {
      <a class="icon-btn" [routerLink]="link" [attr.aria-label]="nextLabel()">
        <app-icon name="forward" />
      </a>
    } @else {
      <span class="icon-btn" aria-disabled="true"><app-icon name="forward" /></span>
    }
  `,
})
export class PeriodSwitcher {
  /** The period shown, for example "December 2026". */
  readonly label = input.required<string>();
  /**
   * State of the period, for example "Day 4 of 6" or "ended on 28 November". Content projected
   * into the switcher is added to it, for states with a countdown.
   */
  readonly detail = input('');
  /** Link to the earlier period, or null for the oldest one. */
  readonly previous = input<string | readonly unknown[] | null>(null);
  /** Link to the later period, or null for the newest one. */
  readonly next = input<string | readonly unknown[] | null>(null);
  readonly previousLabel = input.required<string>();
  readonly nextLabel = input.required<string>();
  /** Id of the heading, so that the surrounding section can point to it. */
  readonly headingId = input<string | null>(null);
}
