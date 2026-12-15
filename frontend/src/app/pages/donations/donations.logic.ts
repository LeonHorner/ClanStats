import { ApiType } from '../../api/api';

type Member = ApiType<'MemberDonationsResponse'>;
type Season = ApiType<'DonationSeasonResponse'>;

export interface DonationRow {
  readonly rank: number;
  readonly name: string;
  readonly tag: string;
  readonly donated: number;
  readonly received: number;
}

/**
 * The month a season is named after, `YYYY-MM`: seasons start on the last Monday of the month
 * before, so ten days after the start always lie in it.
 */
export function seasonMonth(season: Season): string {
  return new Date(Date.parse(season.start) + 10 * 86_400_000).toISOString().slice(0, 7);
}

/** Members ranked by troops donated, then by name. */
export function donationRows(members: readonly Member[]): DonationRow[] {
  return [...members]
    .sort((a, b) => b.donated - a.donated || a.name.localeCompare(b.name))
    .map((member, index) => ({
      rank: index + 1,
      name: member.name,
      tag: member.tag,
      donated: member.donated,
      received: member.received,
    }));
}

/** Troops donated and received by all members, or on all days, together. */
export function donationTotals(entries: readonly { donated: number; received: number }[]): {
  donated: number;
  received: number;
} {
  return entries.reduce(
    (totals, entry) => ({
      donated: totals.donated + entry.donated,
      received: totals.received + entry.received,
    }),
    { donated: 0, received: 0 },
  );
}
