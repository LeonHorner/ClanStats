import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';
import { Pill, PillTone } from '../../ui/pill';

/** The result of a war as a pill: victory, defeat or draw, or "running" before the end. */
@Component({
  selector: 'app-war-result',
  imports: [Pill],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `<app-pill [tone]="view().tone">{{ view().label }}</app-pill>`,
})
export class WarResult {
  readonly result = input.required<string | null | undefined>();

  protected readonly view = computed((): { tone: PillTone; label: string } => {
    switch (this.result()) {
      case 'win':
        return { tone: 'ok', label: $localize`:@@war.win:Victory` };
      case 'lose':
        return { tone: 'bad', label: $localize`:@@war.lose:Defeat` };
      case 'tie':
        return { tone: 'info', label: $localize`:@@war.tie:Draw` };
      default:
        return { tone: 'warn', label: $localize`:@@war.running:running` };
    }
  });
}
