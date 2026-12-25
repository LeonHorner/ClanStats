import {
  ChangeDetectionStrategy,
  Component,
  LOCALE_ID,
  computed,
  inject,
  input,
} from '@angular/core';
import { DecimalPipe, NgTemplateOutlet } from '@angular/common';
import { httpResource } from '@angular/common/http';
import { RouterLink } from '@angular/router';
import { ApiType } from '../../api/api';
import { clanApi, clanLink } from '../../core/api-paths';
import { CLOCK } from '../../core/clock';
import { formatDay, formatMonthName } from '../../core/dates';
import { Duration } from '../../ui/duration';
import { Icon } from '../../ui/icon';
import { ProgressBar } from '../../ui/progress-bar';
import { Skeleton } from '../../ui/skeleton';
import { CLAN_TOP_TIER, eventProgress } from '../clan-games/clan-games.logic';
import { donationTotals } from '../donations/donations.logic';
import { warPhase } from '../wars/wars.logic';

/** A visited clan with its latest war, Clan Games and donations. */
@Component({
  selector: 'app-clan-card',
  imports: [DecimalPipe, NgTemplateOutlet, RouterLink, Duration, Icon, ProgressBar, Skeleton],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './clan-card.html',
  styleUrl: './clan-card.scss',
  host: { class: 'card' },
})
export class ClanCard {
  readonly clan = input.required<ApiType<'ClanSummaryResponse'>>();

  private readonly locale = inject(LOCALE_ID);
  private readonly now = inject(CLOCK);

  protected readonly link = computed(() => clanLink(this.clan().tag));
  protected readonly wars = httpResource<ApiType<'PageWarResponse'>>(() =>
    clanApi(this.clan().tag, '/wars?limit=1'),
  );
  protected readonly events = httpResource<ApiType<'PageClanGamesSeasonResponse'>>(() =>
    clanApi(this.clan().tag, '/clan-games?limit=1'),
  );
  protected readonly donations = httpResource<ApiType<'ClanDonationsResponse'>>(() =>
    clanApi(this.clan().tag, '/donations'),
  );

  protected readonly topTier = CLAN_TOP_TIER;
  protected readonly war = computed(() => {
    const war = this.wars.hasValue() ? this.wars.value().items.at(0) : undefined;
    return war ? { ...war, phase: warPhase(war, this.now()), ended: this.ended(war) } : null;
  });
  protected readonly event = computed(() => {
    const event = this.events.hasValue() ? this.events.value().items.at(0) : undefined;
    return event
      ? {
          points: event.totalPoints,
          running: eventProgress(event.start, event.end, this.now()).running,
          month: formatMonthName(event.start, this.locale),
        }
      : null;
  });
  protected readonly donated = computed(() =>
    this.donations.hasValue()
      ? {
          troops: donationTotals(this.donations.value().members).donated,
          month: formatMonthName(this.donations.value().from, this.locale),
        }
      : null,
  );

  private ended(war: ApiType<'WarResponse'>): string {
    const day = formatDay(war.endTime, this.locale);
    switch (war.result) {
      case 'win':
        return $localize`:@@home.warWon:Victory on ${day}:date:`;
      case 'lose':
        return $localize`:@@home.warLost:Defeat on ${day}:date:`;
      case 'tie':
        return $localize`:@@home.warDrawn:Draw on ${day}:date:`;
      default:
        return $localize`:@@war.endedOn:Ended on ${day}:date:`;
    }
  }
}
