import { ChangeDetectionStrategy, Component, input } from '@angular/core';

/**
 * The ClanStats banner, by day in the light and by night in the dark theme. Decorative: the
 * product name always stands next to it.
 */
@Component({
  selector: 'app-brand-mark',
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: {
    'aria-hidden': 'true',
    '[style.width.px]': 'size()',
    '[style.height.px]': 'size()',
  },
  styleUrl: './brand-mark.scss',
  template: '',
})
export class BrandMark {
  /** Side length in pixels, up to 36 for a sharp picture on every screen. */
  readonly size = input(36);
}
