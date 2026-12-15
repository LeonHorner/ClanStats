import { ChangeDetectionStrategy, Component, input } from '@angular/core';
import { ApiType } from '../api/api';
import { Duration } from './duration';

/**
 * Tells that a member joined the clan during a Clan Games event: on which day, and how much time
 * of the event was left then.
 */
@Component({
  selector: 'app-late-join-hint',
  imports: [Duration],
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: { class: 'row-hint' },
  template: `<ng-container i18n="@@clanGames.lateJoin"
    >Joined on day {{ lateJoin().day }} ·
    <app-duration [seconds]="lateJoin().remainingSeconds" /> left then</ng-container
  >`,
})
export class LateJoinHint {
  readonly lateJoin = input.required<ApiType<'ClanGamesLateJoinResponse'>>();
}
