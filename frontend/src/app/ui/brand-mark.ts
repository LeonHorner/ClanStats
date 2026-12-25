import { ChangeDetectionStrategy, Component, input } from '@angular/core';

/** The ClanStats banner. Decorative: the product name always stands next to it. */
@Component({
  selector: 'app-brand-mark',
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: { 'aria-hidden': 'true' },
  styles: `
    :host {
      display: inline-flex;
      flex: none;
    }
    img {
      border-radius: 22%;
    }
  `,
  template: `<img
    src="icons/brand-mark.webp"
    alt=""
    [attr.width]="size()"
    [attr.height]="size()"
  />`,
})
export class BrandMark {
  /** Side length in pixels, up to 36 for a sharp picture on every screen. */
  readonly size = input(36);
}
