import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';
import { TargetStatus } from '../api/api';
import { Pill, PillTone } from './pill';

const TONES: Record<TargetStatus, PillTone> = { reached: 'ok', in_progress: 'warn', missed: 'bad' };

/** A member's Clan Games status as a pill: reached, on the way, or missed after the event. */
@Component({
  selector: 'app-target-status',
  imports: [Pill],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `<app-pill [tone]="tone()">{{ label() }}</app-pill>`,
})
export class TargetStatusPill {
  readonly status = input.required<TargetStatus>();

  protected readonly tone = computed(() => TONES[this.status()]);
  protected readonly label = computed(
    () =>
      ({
        reached: $localize`:@@status.reached:reached`,
        in_progress: $localize`:@@status.inProgress:on the way`,
        missed: $localize`:@@status.missed:missed`,
      })[this.status()],
  );
}
