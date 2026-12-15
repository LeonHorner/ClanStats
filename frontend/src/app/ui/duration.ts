import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';
import { splitDuration } from '../core/periods';

/**
 * A duration in days and hours ("1 day 20 h"), or in hours and minutes below a day when `minutes`
 * is set ("6 h 12 min").
 */
@Component({
  selector: 'app-duration',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @let d = parts();
    @if (d.days > 0) {
      <ng-container i18n="@@duration.daysHours"
        >{d.days, plural, =1 {1 day} other {{{ d.days }} days}} {{ d.hours }} h</ng-container
      >
    } @else if (minutes()) {
      <ng-container i18n="@@duration.hoursMinutes"
        >{{ d.hours }} h {{ d.minutes }} min</ng-container
      >
    } @else {
      <ng-container i18n="@@duration.hours">{{ d.hours }} h</ng-container>
    }
  `,
})
export class Duration {
  readonly seconds = input.required<number>();
  readonly minutes = input(false);

  protected readonly parts = computed(() => ({
    ...splitDuration(this.seconds()),
    minutes: Math.floor((Math.max(0, this.seconds()) % 3600) / 60),
  }));
}
