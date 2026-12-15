import {
  ChangeDetectionStrategy,
  Component,
  LOCALE_ID,
  computed,
  inject,
  input,
} from '@angular/core';
import { DecimalPipe } from '@angular/common';
import { httpResource } from '@angular/common/http';
import { RouterLink } from '@angular/router';
import { ApiType } from '../../api/api';
import { playerLink } from '../../core/api-paths';
import { CLOCK } from '../../core/clock';
import { formatDayRange } from '../../core/dates';
import { findPeriod, neighbors, periodAt } from '../../core/periods';
import { Duration } from '../../ui/duration';
import { ErrorState } from '../../ui/error-state';
import { Missing } from '../../ui/missing';
import { PeriodSwitcher } from '../../ui/period-switcher';
import { Pill } from '../../ui/pill';
import { Skeleton } from '../../ui/skeleton';
import { ClanHead } from '../clan/clan-head';
import { ClanPage } from '../clan/clan-page';
import { WarTabs } from '../wars/war-tabs';
import { raidMedals, raidRows } from './raid-weekends.logic';

/** A clan's Raid Weekends in the Clan Capital, one at a time with every member's attacks. */
@Component({
  selector: 'app-raid-weekends',
  imports: [
    DecimalPipe,
    RouterLink,
    Duration,
    ErrorState,
    Missing,
    PeriodSwitcher,
    Pill,
    Skeleton,
    ClanHead,
    WarTabs,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './raid-weekends.html',
})
export class RaidWeekends {
  /** The weekend's start from the URL; the newest weekend without it. */
  readonly weekend = input<string>();

  protected readonly page = inject(ClanPage);
  private readonly locale = inject(LOCALE_ID);
  private readonly now = inject(CLOCK);

  protected readonly title = $localize`:@@nav.raidWeekends:Raid Weekends`;

  protected readonly weekends = httpResource<ApiType<'PageRaidWeekendResponse'>>(() =>
    this.page.api('/raid-weekends?limit=100'),
  );
  private readonly items = computed(() =>
    this.weekends.hasValue() ? this.weekends.value().items : [],
  );
  private readonly index = computed(() =>
    findPeriod(this.items(), this.weekend() ?? null, (weekend) => weekend.startTime),
  );
  protected readonly selected = computed(() => periodAt(this.items(), this.index()));
  protected readonly missing = computed(
    () => this.weekends.hasValue() && this.weekend() !== undefined && this.index() < 0,
  );

  protected readonly details = httpResource<ApiType<'RaidWeekendDetailsResponse'>>(() => {
    const weekend = this.selected();
    return weekend ? this.page.api('/raid-weekends/' + weekend.startTime) : undefined;
  });
  protected readonly rows = computed(() =>
    this.details.hasValue() ? raidRows(this.details.value().members) : [],
  );
  protected readonly medals = computed(() => {
    const weekend = this.selected();
    return weekend ? raidMedals(weekend) : null;
  });
  protected readonly secondsLeft = computed(() => {
    const weekend = this.selected();
    return weekend
      ? Math.max(0, Math.round((Date.parse(weekend.endTime) - this.now().getTime()) / 1000))
      : 0;
  });

  protected readonly period = computed(() => {
    const weekend = this.selected();
    if (!weekend) {
      return null;
    }
    return {
      label: formatDayRange(weekend.startTime, weekend.endTime, this.locale),
      ...neighbors(this.items(), this.index(), (item) =>
        this.page.link('/raid-weekends/' + item.startTime),
      ),
    };
  });

  protected readonly previousLabel = $localize`:@@raids.previous:Earlier weekend`;
  protected readonly nextLabel = $localize`:@@raids.next:Later weekend`;
  protected readonly missingTitle = $localize`:@@raids.missingTitle:Raid Weekend not found`;
  protected readonly missingText = $localize`:@@raids.missingText:ClanStats has no Raid Weekend of this clan that started at this time. Pick another weekend.`;

  protected playerLink(tag: string): string {
    return playerLink(tag);
  }
}
