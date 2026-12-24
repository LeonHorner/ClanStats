import {
  ChangeDetectionStrategy,
  Component,
  LOCALE_ID,
  computed,
  inject,
  input,
} from '@angular/core';
import { DecimalPipe, PercentPipe } from '@angular/common';
import { httpResource } from '@angular/common/http';
import { RouterLink } from '@angular/router';
import { ApiType } from '../../api/api';
import { playerLink } from '../../core/api-paths';
import { CLOCK } from '../../core/clock';
import { formatDay, formatMonth } from '../../core/dates';
import { findPeriod, monthKey, neighbors, periodAt } from '../../core/periods';
import { Bar, BarChart } from '../../ui/bar-chart';
import { ErrorState } from '../../ui/error-state';
import { LateJoinHint } from '../../ui/late-join-hint';
import { Missing } from '../../ui/missing';
import { PeriodSwitcher } from '../../ui/period-switcher';
import { Pill } from '../../ui/pill';
import { ProgressBar } from '../../ui/progress-bar';
import { Skeleton } from '../../ui/skeleton';
import { TargetStatusPill } from '../../ui/target-status';
import { ClanHead } from '../clan/clan-head';
import { ClanPage } from '../clan/clan-page';
import {
  CLAN_TOP_TIER,
  StatusFilter,
  averagePoints,
  clanGamesRows,
  commonTarget,
  dayValues,
  eventProgress,
  filterRows,
  parseStatusFilter,
  statusCounts,
} from './clan-games.logic';

/** A clan's Clan Games: one event per month, with the clan's progress and every member's. */
@Component({
  selector: 'app-clan-games',
  imports: [
    DecimalPipe,
    PercentPipe,
    RouterLink,
    BarChart,
    ErrorState,
    LateJoinHint,
    Missing,
    PeriodSwitcher,
    Pill,
    ProgressBar,
    Skeleton,
    TargetStatusPill,
    ClanHead,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './clan-games.html',
})
export class ClanGames {
  /** The event's month from the URL, `YYYY-MM`; the newest event without it. */
  readonly season = input<string>();
  /** The status filter from the URL's query. */
  readonly status = input<string>();

  protected readonly page = inject(ClanPage);
  private readonly locale = inject(LOCALE_ID);
  private readonly now = inject(CLOCK);

  protected readonly title = $localize`:@@nav.clanGames:Clan Games`;
  protected readonly topTier = CLAN_TOP_TIER;

  protected readonly events = httpResource<ApiType<'PageClanGamesSeasonResponse'>>(() =>
    this.page.api('/clan-games?limit=100'),
  );
  private readonly items = computed(() =>
    this.events.hasValue() ? this.events.value().items : [],
  );
  private readonly index = computed(() =>
    findPeriod(this.items(), this.season() ?? null, (event) => monthKey(event.start)),
  );
  protected readonly event = computed(() => periodAt(this.items(), this.index()));
  protected readonly missing = computed(
    () => this.events.hasValue() && this.season() !== undefined && this.index() < 0,
  );

  protected readonly results = httpResource<ApiType<'ClanGamesResultResponse'>[]>(() => {
    const event = this.event();
    return event ? this.page.api(`/clan-games/${event.start}`) : undefined;
  });
  protected readonly days = httpResource<ApiType<'ClanGamesDaysResponse'>>(() => {
    const event = this.event();
    return event ? this.page.api(`/clan-games/${event.start}/days`) : undefined;
  });

  protected readonly progress = computed(() => {
    const event = this.event();
    return event ? eventProgress(event.start, event.end, this.now()) : null;
  });

  protected readonly period = computed(() => {
    const event = this.event();
    const progress = this.progress();
    if (!event || !progress) {
      return null;
    }
    const links = neighbors(this.items(), this.index(), (item) =>
      this.page.link('/clan-games/' + monthKey(item.start)),
    );
    let detail: string;
    if (progress.running) {
      detail = $localize`:@@clanGames.dayOf:Day ${progress.day}:day: of ${progress.days}:days:`;
    } else if (this.now().getTime() < Date.parse(event.start)) {
      detail = $localize`:@@clanGames.startsOn:Starts on ${formatDay(event.start, this.locale)}:date:`;
    } else {
      detail = $localize`:@@clanGames.endedOn:Ended on ${formatDay(event.end, this.locale)}:date:`;
    }
    return { label: formatMonth(event.start, this.locale), detail, ...links };
  });

  protected readonly allRows = computed(() =>
    this.results.hasValue() ? clanGamesRows(this.results.value()) : [],
  );
  protected readonly filter = computed(() => parseStatusFilter(this.status()));
  protected readonly rows = computed(() => filterRows(this.allRows(), this.filter()));
  protected readonly counts = computed(() => statusCounts(this.allRows()));
  protected readonly average = computed(() => averagePoints(this.allRows()));
  /** False for events of which only the totals are known, such as imported history. */
  protected readonly hasDays = computed(
    () => !this.days.hasValue() || this.days.value().days.length > 0,
  );
  protected readonly target = computed(() => commonTarget(this.allRows()));
  protected readonly hasTargets = computed(() => this.allRows().some((row) => row.target !== null));

  protected readonly filters = computed(() => {
    const counts = this.counts();
    const options: { value: StatusFilter; label: string }[] = [
      {
        value: 'all',
        label: $localize`:@@clanGames.filterAll:All ${this.allRows().length}:count:`,
      },
      {
        value: 'reached',
        label: $localize`:@@clanGames.filterReached:Reached ${counts.reached}:count:`,
      },
      {
        value: 'open',
        label: $localize`:@@clanGames.filterOpen:Open ${counts.inProgress + counts.missed}:count:`,
      },
    ];
    return options.map((option) => ({
      ...option,
      query: { status: option.value === 'all' ? null : option.value },
      current: option.value === this.filter(),
    }));
  });

  protected readonly bars = computed<Bar[]>(() => {
    const progress = this.progress();
    if (!progress || !this.days.hasValue()) {
      return [];
    }
    return dayValues(this.days.value().days, progress).map((value, index) => {
      const day = index + 1;
      const today = progress.running && day === progress.day;
      return {
        label: today
          ? $localize`:@@clanGames.today:today`
          : $localize`:@@clanGames.dayShort:Day ${day}:day:`,
        value,
        current: today,
      };
    });
  });

  protected readonly chartCaption = $localize`:@@clanGames.chartCaption:Clan points per day`;
  protected readonly previousLabel = $localize`:@@clanGames.previous:Earlier Clan Games`;
  protected readonly nextLabel = $localize`:@@clanGames.next:Later Clan Games`;
  protected readonly missingTitle = $localize`:@@clanGames.missingTitle:No Clan Games in this month`;
  protected readonly missingText = $localize`:@@clanGames.missingText:ClanStats has no Clan Games of this clan in this month. Pick another month.`;

  protected playerLink(tag: string): string {
    return playerLink(tag);
  }

  protected progressLabel(name: string): string {
    return $localize`:@@clanGames.memberProgress:Progress of ${name}:name:`;
  }
}
