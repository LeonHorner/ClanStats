import { ChangeDetectionStrategy, Component, input } from '@angular/core';

/** Names of the icons the interface uses. */
export type IconName =
  | 'home'
  | 'trophy'
  | 'swords'
  | 'league'
  | 'castle'
  | 'gift'
  | 'people'
  | 'player'
  | 'clan'
  | 'family'
  | 'search'
  | 'settings'
  | 'sun'
  | 'moon'
  | 'close'
  | 'back'
  | 'forward'
  | 'down'
  | 'up'
  | 'star';

/**
 * A line icon drawn in the current text color. Icons are decorative: the text next to them, or an
 * `aria-label` on the surrounding button, names the action.
 */
@Component({
  selector: 'app-icon',
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: { class: 'icon', 'aria-hidden': 'true' },
  styles: `
    :host {
      display: inline-flex;
      flex: none;
    }
  `,
  template: `
    <svg
      [attr.width]="size()"
      [attr.height]="size()"
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      stroke-width="2.2"
      stroke-linecap="round"
      stroke-linejoin="round"
    >
      @switch (name()) {
        @case ('home') {
          <path d="M3 11l9-7 9 7" />
          <path d="M5 10v10h14V10" />
        }
        @case ('trophy') {
          <path d="M8 4h8v5a4 4 0 0 1-8 0z" />
          <path d="M8 6H5a3 3 0 0 0 3 4" />
          <path d="M16 6h3a3 3 0 0 1-3 4" />
          <path d="M12 13v4" />
          <path d="M8 20h8" />
        }
        @case ('swords') {
          <path d="M5 19L19 5" />
          <path d="M14 5h5v5" />
          <path d="M19 19L5 5" />
          <path d="M10 5H5v5" />
        }
        @case ('league') {
          <path d="M7 4h10v4a5 5 0 0 1-10 0z" />
          <path d="M12 13v3" />
          <path d="M8 20h8l-1-4H9z" />
          <path d="M4 5h3M17 5h3" />
        }
        @case ('castle') {
          <path d="M4 20V10l4-3v4l4-3 4 3V7l4 3v10z" />
          <path d="M10 20v-4h4v4" />
        }
        @case ('gift') {
          <rect x="4" y="9" width="16" height="11" rx="1" />
          <path d="M12 9v11" />
          <path d="M4 13h16" />
          <path d="M12 9c-2-4-6-4-6-1s6 1 6 1c0 0 6 2 6-1s-4-3-6 1" />
        }
        @case ('people') {
          <circle cx="9" cy="8" r="3.2" />
          <path d="M3 20c0-3.3 2.7-6 6-6s6 2.7 6 6" />
          <circle cx="17" cy="9" r="2.5" />
          <path d="M16 14.2c2.8.3 5 2.6 5 5.8" />
        }
        @case ('player') {
          <circle cx="12" cy="8" r="4" />
          <path d="M4.5 20.5c0-4 3.3-6.5 7.5-6.5s7.5 2.5 7.5 6.5" />
        }
        @case ('clan') {
          <path d="M12 3l8 2.7v6.3c0 4.7-3.3 7.5-8 9-4.7-1.5-8-4.3-8-9V5.7z" />
        }
        @case ('family') {
          <path d="M3 20V9l3-2 3 2v11" />
          <path d="M15 20V9l3-2 3 2v11" />
          <path d="M9 20v-8l3-2 3 2v8" />
          <path d="M2 20h20" />
        }
        @case ('search') {
          <circle cx="11" cy="11" r="6.5" />
          <path d="M16 16l4.5 4.5" />
        }
        @case ('settings') {
          <path
            d="M8.4 5.8Q9.3 5.3 9.5 3.6Q9.8 1.9 12 1.9Q14.2 1.9 14.5 3.6Q14.7 5.3 15.6 5.8Q16.5 6.3 18 5.7Q19.6 5 20.7 7Q21.8 8.9 20.5 9.9Q19.1 11 19.1 12Q19.1 13 20.5 14.1Q21.8 15.1 20.7 17Q19.6 19 18 18.3Q16.5 17.7 15.6 18.2Q14.7 18.7 14.5 20.4Q14.2 22.1 12 22.1Q9.8 22.1 9.5 20.4Q9.3 18.7 8.4 18.2Q7.5 17.7 6 18.3Q4.4 19 3.3 17Q2.2 15.1 3.5 14.1Q4.9 13 4.9 12Q4.9 11 3.5 9.9Q2.2 8.9 3.3 7Q4.4 5 6 5.7Q7.5 6.3 8.4 5.8z"
          />
          <circle cx="12" cy="12" r="3" />
        }
        @case ('sun') {
          <circle cx="12" cy="12" r="4" />
          <path
            d="M12 2v2M12 20v2M4.9 4.9l1.4 1.4M17.7 17.7l1.4 1.4M2 12h2M20 12h2M4.9 19.1l1.4-1.4M17.7 6.3l1.4-1.4"
          />
        }
        @case ('moon') {
          <path d="M20 14.5A8 8 0 0 1 9.5 4a8 8 0 1 0 10.5 10.5z" />
        }
        @case ('close') {
          <path d="M6 6l12 12M18 6L6 18" />
        }
        @case ('back') {
          <path d="M15 5l-7 7 7 7" />
        }
        @case ('forward') {
          <path d="M9 5l7 7-7 7" />
        }
        @case ('down') {
          <path d="M5 9l7 7 7-7" />
        }
        @case ('up') {
          <path d="M5 15l7-7 7 7" />
        }
        @case ('star') {
          <path
            d="M12 2.5l2.9 6.1 6.6.8-4.9 4.6 1.3 6.6L12 17.3l-5.9 3.3 1.3-6.6-4.9-4.6 6.6-.8z"
          />
        }
      }
    </svg>
  `,
})
export class Icon {
  readonly name = input.required<IconName>();
  readonly size = input(22);
}
