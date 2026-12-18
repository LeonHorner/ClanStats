import {
  ChangeDetectionStrategy,
  Component,
  LOCALE_ID,
  computed,
  inject,
  signal,
} from '@angular/core';
import { DecimalPipe } from '@angular/common';
import { httpResource } from '@angular/common/http';
import { RouterLink } from '@angular/router';
import { ApiType } from '../../api/api';
import { playerLink } from '../../core/api-paths';
import { formatDate } from '../../core/dates';
import { ErrorState } from '../../ui/error-state';
import { Skeleton } from '../../ui/skeleton';
import { ClanHead } from '../clan/clan-head';
import { ClanPage } from '../clan/clan-page';
import { DEFAULT_SORT, MemberSortKey, memberRows, nextSort } from './members.logic';

/** The clan's current members, searchable by name and tag. */
@Component({
  selector: 'app-members',
  imports: [DecimalPipe, RouterLink, ErrorState, Skeleton, ClanHead],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './members.html',
})
export class Members {
  protected readonly page = inject(ClanPage);
  private readonly locale = inject(LOCALE_ID);

  protected readonly title = $localize`:@@nav.members:Members`;
  protected readonly query = signal('');

  protected readonly members = httpResource<ApiType<'ClanMemberResponse'>[]>(() =>
    this.page.api('/members'),
  );
  protected readonly donations = httpResource<ApiType<'ClanDonationsResponse'>>(() =>
    this.page.api('/donations'),
  );
  /** Troops each member donated in the current season, by tag. */
  protected readonly donated = computed(
    () =>
      new Map(
        this.donations.hasValue()
          ? this.donations.value().members.map((member) => [member.tag, member.donated])
          : [],
      ),
  );
  protected readonly sort = signal(DEFAULT_SORT);
  protected readonly rows = computed(() =>
    this.members.hasValue()
      ? memberRows(this.members.value(), this.query(), this.sort(), this.donated())
      : [],
  );

  protected sortBy(key: MemberSortKey): void {
    this.sort.update((current) => nextSort(current, key));
  }

  /** Arrow after the sorted column's name. */
  protected sortMark(key: MemberSortKey): string {
    const sort = this.sort();
    if (sort.key !== key) {
      return '';
    }
    return sort.descending ? '↓' : '↑';
  }

  /** `aria-sort` of a column header: only the sorted column has one. */
  protected ariaSort(key: MemberSortKey): string | null {
    const sort = this.sort();
    if (sort.key !== key) {
      return null;
    }
    return sort.descending ? 'descending' : 'ascending';
  }

  protected role(role: string): string {
    switch (role) {
      case 'leader':
        return $localize`:@@role.leader:Leader`;
      case 'co_leader':
        return $localize`:@@role.coLeader:Co-leader`;
      case 'elder':
        return $localize`:@@role.elder:Elder`;
      default:
        return $localize`:@@role.member:Member`;
    }
  }

  protected since(timestamp: string): string {
    return formatDate(timestamp, this.locale);
  }

  protected playerLink(tag: string): string {
    return playerLink(tag);
  }

  protected search(event: Event): void {
    this.query.set((event.target as HTMLInputElement).value);
  }
}
