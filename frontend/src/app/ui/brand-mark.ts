import { ChangeDetectionStrategy, Component, input } from '@angular/core';

/** The ClanStats shield. Decorative: the product name always stands next to it. */
@Component({
  selector: 'app-brand-mark',
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: { 'aria-hidden': 'true' },
  styles: `
    :host {
      display: inline-flex;
      flex: none;
    }
    .shield {
      fill: var(--shield-a);
      stroke: var(--text);
    }
    .star {
      fill: var(--shield-b);
      stroke: var(--text);
    }
  `,
  template: `
    <svg [attr.width]="size()" [attr.height]="size() * 1.1" viewBox="0 0 52 58">
      <path
        class="shield"
        d="M26 3l21 7v17c0 14-9 23-21 28C14 50 5 41 5 27V10z"
        stroke-width="2.5"
        stroke-linejoin="round"
      />
      <path
        class="star"
        d="M26 14l4 8 9 1-6.5 6 1.7 9L26 34l-8.2 4 1.7-9L13 23l9-1z"
        stroke-width="2"
        stroke-linejoin="round"
      />
    </svg>
  `,
})
export class BrandMark {
  readonly size = input(36);
}
