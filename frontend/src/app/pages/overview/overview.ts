import { ChangeDetectionStrategy, Component, LOCALE_ID, computed, inject } from '@angular/core';
import { DecimalPipe } from '@angular/common';
import { httpResource } from '@angular/common/http';
import { RouterLink } from '@angular/router';
import { ApiType } from '../../api/api';
import { playerLink } from '../../core/api-paths';
import { CLOCK } from '../../core/clock';
import { formatMonth, formatMonthKey } from '../../core/dates';
import { Bar, BarChart } from '../../ui/bar-chart';
import { Duration } from '../../ui/duration';
import { HistoryChart } from '../../ui/history-chart';
import { warResultSeries } from '../../core/war-results';
import { Icon } from '../../ui/icon';
import { LateJoinHint } from '../../ui/late-join-hint';
import { Pill } from '../../ui/pill';
import { ProgressBar } from '../../ui/progress-bar';
import { Skeleton } from '../../ui/skeleton';
import { TargetStatusPill } from '../../ui/target-status';
import { ClanHead } from '../clan/clan-head';
import { ClanPage } from '../clan/clan-page';
import {
  CLAN_TOP_TIER,
  averagePoints,
  clanGamesRows,
  dayValues,
  eventProgress,
  statusCounts,
} from '../clan-games/clan-games.logic';
import { donationTotals } from '../donations/donations.logic';
import { warPhase } from '../wars/wars.logic';
import { warResultsByMonth } from './overview.logic';

const TOP = 5;

/** A clan's start page: the latest of every kind of event at a glance. */
@Component({
  selector: 'app-overview',
  imports: [
    DecimalPipe,
    RouterLink,
    BarChart,
    Duration,
    HistoryChart,
    Icon,
    LateJoinHint,
    Pill,
    ProgressBar,
    Skeleton,
    TargetStatusPill,
    ClanHead,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './overview.html',
})
export class Overview {
  protected readonly page = inject(ClanPage);
  private readonly locale = inject(LOCALE_ID);
  private readonly now = inject(CLOCK);

  protected readonly title = $localize`:@@nav.overview:Overview`;
  protected readonly topTier = CLAN_TOP_TIER;

  protected readonly events = httpResource<ApiType<'PageClanGamesSeasonResponse'>>(() =>
    this.page.api('/clan-games?limit=100'),
  );
  protected readonly event = computed(() =>
    this.events.hasValue() ? (this.events.value().items.at(0) ?? null) : null,
  );
  protected readonly results = httpResource<ApiType<'ClanGamesResultResponse'>[]>(() => {
    const event = this.event();
    return event ? this.page.api(`/clan-games/${event.start}`) : undefined;
  });
  protected readonly days = httpResource<ApiType<'ClanGamesDaysResponse'>>(() => {
    const event = this.event();
    return event ? this.page.api(`/clan-games/${event.start}/days`) : undefined;
  });
  protected readonly wars = httpResource<ApiType<'PageWarResponse'>>(() =>
    this.page.api('/wars?limit=100'),
  );
  protected readonly raids = httpResource<ApiType<'PageRaidWeekendResponse'>>(() =>
    this.page.api('/raid-weekends?limit=1'),
  );
  protected readonly donations = httpResource<ApiType<'ClanDonationsResponse'>>(() =>
    this.page.api('/donations'),
  );
  protected readonly families = httpResource<ApiType<'FamilyResponse'>[]>(() => '/api/v1/families');

  protected readonly progress = computed(() => {
    const event = this.event();
    return event ? eventProgress(event.start, event.end, this.now()) : null;
  });
  protected readonly eventLabel = computed(() => {
    const event = this.event();
    const progress = this.progress();
    if (!event || !progress) {
      return '';
    }
    return progress.running
      ? $localize`:@@overview.clanGamesRunning:Clan Games · day ${progress.day}:day: of ${progress.days}:days:`
      : $localize`:@@overview.clanGamesMonth:Clan Games · ${formatMonth(event.start, this.locale)}:month:`;
  });
  protected readonly rows = computed(() =>
    this.results.hasValue() ? clanGamesRows(this.results.value()) : [],
  );
  protected readonly top = computed(() => this.rows().slice(0, TOP));
  protected readonly average = computed(() => averagePoints(this.rows()));
  /** False for events of which only the totals are known, such as imported history. */
  protected readonly hasDays = computed(
    () => !this.days.hasValue() || this.days.value().days.length > 0,
  );
  protected readonly counts = computed(() => statusCounts(this.rows()));
  protected readonly bars = computed<Bar[]>(() => {
    const progress = this.progress();
    if (!progress || !this.days.hasValue()) {
      return [];
    }
    return dayValues(this.days.value().days, progress).map((value, index) => {
      const today = progress.running && index + 1 === progress.day;
      return {
        label: today
          ? $localize`:@@clanGames.today:today`
          : $localize`:@@clanGames.dayShort:Day ${index + 1}:day:`,
        value,
        current: today,
      };
    });
  });

  protected readonly war = computed(() =>
    this.wars.hasValue() ? (this.wars.value().items.at(0) ?? null) : null,
  );
  protected readonly phase = computed(() => {
    const war = this.war();
    return war ? warPhase(war, this.now()) : null;
  });
  protected readonly raid = computed(() =>
    this.raids.hasValue() ? (this.raids.value().items.at(0) ?? null) : null,
  );
  protected readonly donated = computed(() =>
    this.donations.hasValue() ? donationTotals(this.donations.value().members).donated : null,
  );
  protected readonly donationMonth = computed(() =>
    this.donations.hasValue() ? formatMonth(this.donations.value().from, this.locale) : '',
  );
  protected readonly family = computed(() =>
    this.families.hasValue()
      ? (this.families
          .value()
          .find((family) => family.clans.some((clan) => clan.tag === this.page.tag())) ?? null)
      : null,
  );

  /** Clan Games totals of the recorded events, oldest first. */
  protected readonly clanGamesHistory = computed(() => {
    const events = this.events.hasValue() ? [...this.events.value().items].reverse() : [];
    return {
      labels: events.map((event) => formatMonth(event.start, this.locale)),
      series: [
        {
          name: $localize`:@@overview.clanPoints:Clan points`,
          values: events.map((event) => event.totalPoints),
          kind: 'bar' as const,
        },
      ],
    };
  });
  /** Victories, defeats and draws of the ended wars per month. */
  protected readonly warHistory = computed(() => {
    const months = this.wars.hasValue() ? warResultsByMonth(this.wars.value().items) : [];
    return {
      labels: months.map((month) => formatMonthKey(month.month, this.locale)),
      series: warResultSeries(months),
    };
  });

  protected readonly chartCaption = $localize`:@@clanGames.chartCaption:Clan points per day`;
  protected readonly clanGamesHistoryCaption = $localize`:@@overview.clanGamesHistoryCaption:Clan points of each Clan Games event`;
  protected readonly warHistoryCaption = $localize`:@@overview.warHistoryCaption:Victories, draws and defeats of ended wars per month`;

  protected playerLink(tag: string): string {
    return playerLink(tag);
  }
}
