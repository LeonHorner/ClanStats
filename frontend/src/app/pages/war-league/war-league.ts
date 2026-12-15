import {
  ChangeDetectionStrategy,
  Component,
  LOCALE_ID,
  computed,
  inject,
  input,
} from '@angular/core';
import { httpResource } from '@angular/common/http';
import { RouterLink } from '@angular/router';
import { ApiType } from '../../api/api';
import { playerLink } from '../../core/api-paths';
import { formatMonthKey } from '../../core/dates';
import { findPeriod, neighbors, periodAt } from '../../core/periods';
import { ErrorState } from '../../ui/error-state';
import { Missing } from '../../ui/missing';
import { PeriodSwitcher } from '../../ui/period-switcher';
import { Pill } from '../../ui/pill';
import { Skeleton } from '../../ui/skeleton';
import { ClanHead } from '../clan/clan-head';
import { ClanPage } from '../clan/clan-page';
import { WarResult } from '../wars/war-result';
import { WarTabs } from '../wars/war-tabs';
import { leagueRounds, leagueRows } from './war-league.logic';

/** A clan's Clan War League seasons, one at a time with its rounds and members. */
@Component({
  selector: 'app-war-league',
  imports: [
    RouterLink,
    ErrorState,
    Missing,
    PeriodSwitcher,
    Pill,
    Skeleton,
    ClanHead,
    WarResult,
    WarTabs,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './war-league.html',
})
export class WarLeague {
  /** The season from the URL, `YYYY-MM`; the newest season without it. */
  readonly season = input<string>();

  protected readonly page = inject(ClanPage);
  private readonly locale = inject(LOCALE_ID);

  protected readonly title = $localize`:@@nav.warLeague:Clan War League`;

  protected readonly seasons = httpResource<ApiType<'LeagueSeasonResponse'>[]>(() =>
    this.page.api('/war-league'),
  );
  private readonly items = computed(() =>
    this.seasons.hasValue()
      ? [...this.seasons.value()].sort((a, b) => b.season.localeCompare(a.season))
      : [],
  );
  private readonly index = computed(() =>
    findPeriod(this.items(), this.season() ?? null, (season) => season.season),
  );
  protected readonly selected = computed(() => periodAt(this.items(), this.index()));
  protected readonly missing = computed(
    () => this.seasons.hasValue() && this.season() !== undefined && this.index() < 0,
  );

  protected readonly details = httpResource<ApiType<'LeagueSeasonDetailsResponse'>>(() => {
    const season = this.selected();
    return season ? this.page.api('/war-league/' + season.season) : undefined;
  });

  protected readonly rounds = computed(() =>
    this.details.hasValue() ? leagueRounds(this.details.value().wars) : [],
  );
  protected readonly rows = computed(() =>
    this.details.hasValue() ? leagueRows(this.details.value().members) : [],
  );

  protected readonly period = computed(() => {
    const season = this.selected();
    if (!season) {
      return null;
    }
    const rounds = this.rounds();
    const detail =
      season.state === 'ended'
        ? $localize`:@@league.ended:Ended`
        : rounds.length > 0
          ? $localize`:@@league.roundRunning:Round ${rounds[rounds.length - 1].round}:round: running`
          : $localize`:@@league.running:Running`;
    return {
      label: formatMonthKey(season.season, this.locale),
      detail,
      ...neighbors(this.items(), this.index(), (item) =>
        this.page.link('/war-league/' + item.season),
      ),
    };
  });

  protected readonly previousLabel = $localize`:@@league.previous:Earlier season`;
  protected readonly nextLabel = $localize`:@@league.next:Later season`;
  protected readonly missingTitle = $localize`:@@league.missingTitle:No league season in this month`;
  protected readonly missingText = $localize`:@@league.missingText:ClanStats has no Clan War League season of this clan in this month. Pick another month.`;

  protected playerLink(tag: string): string {
    return playerLink(tag);
  }

  protected warLink(key: string): string {
    return this.page.link('/wars/' + key);
  }
}
