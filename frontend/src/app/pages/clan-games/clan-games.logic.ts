import { ApiType, TargetStatus } from '../../api/api';

export type StatusFilter = 'all' | 'reached' | 'open';

/** A member's line in a Clan Games event. */
export interface ClanGamesRow {
  readonly rank: number;
  readonly name: string;
  readonly tag: string;
  readonly points: number;
  /** Points in every recorded event. */
  readonly pointsInAllEvents: number;
  readonly target: number | null;
  readonly status: TargetStatus | null;
  /** Share of the target reached, 0 to 100, or null without a target. */
  readonly percent: number | null;
  readonly lateJoin: ApiType<'ClanGamesLateJoinResponse'> | null;
}

export interface EventProgress {
  readonly running: boolean;
  /** The current day of a running event, from 1; null when the event does not run. */
  readonly day: number | null;
  readonly days: number;
}

const DAY_MS = 86_400_000;

/** Points of the highest reward tier for the whole clan (verify against the game). */
export const CLAN_TOP_TIER = 50_000;

/** The members of an event, ranked by points, then by name. */
export function clanGamesRows(
  results: readonly ApiType<'ClanGamesResultResponse'>[],
): ClanGamesRow[] {
  return [...results]
    .sort((a, b) => b.points - a.points || a.name.localeCompare(b.name))
    .map((result, index) => {
      const target = result.target ?? null;
      return {
        rank: index + 1,
        name: result.name,
        tag: result.tag,
        points: result.points,
        pointsInAllEvents: result.pointsInAllEvents,
        target,
        status: result.targetStatus ?? null,
        percent: target === null ? null : Math.min(100, Math.round((result.points / target) * 100)),
        lateJoin: result.lateJoin ?? null,
      };
    });
}

/** The mean points of the members, or null without members. */
export function averagePoints(rows: readonly { readonly points: number }[]): number | null {
  return rows.length === 0
    ? null
    : Math.round(rows.reduce((sum, row) => sum + row.points, 0) / rows.length);
}

/** Members matching a status filter; "open" are those on the way or who missed the target. */
export function filterRows(rows: readonly ClanGamesRow[], filter: StatusFilter): ClanGamesRow[] {
  switch (filter) {
    case 'reached':
      return rows.filter((row) => row.status === 'reached');
    case 'open':
      return rows.filter((row) => row.status === 'in_progress' || row.status === 'missed');
    default:
      return [...rows];
  }
}

/** How many members reached the target, are on the way or missed it. */
export function statusCounts(rows: readonly ClanGamesRow[]): {
  reached: number;
  inProgress: number;
  missed: number;
} {
  const count = (status: TargetStatus) => rows.filter((row) => row.status === status).length;
  return { reached: count('reached'), inProgress: count('in_progress'), missed: count('missed') };
}

/** Whether an event runs at a time, which day it is on, and how many days it has. */
export function eventProgress(start: string, end: string, now: Date): EventProgress {
  const startMs = Date.parse(start);
  const endMs = Date.parse(end);
  const nowMs = now.getTime();
  const running = nowMs >= startMs && nowMs < endMs;
  return {
    running,
    day: running ? Math.floor((nowMs - startMs) / DAY_MS) + 1 : null,
    days: Math.ceil((endMs - startMs) / DAY_MS),
  };
}

/** Clan points of each event day; days still to come in a running event are null. */
export function dayValues(
  days: readonly { day: number; points: number }[],
  progress: EventProgress,
): (number | null)[] {
  return Array.from({ length: progress.days }, (_, index) => {
    const day = index + 1;
    if (progress.day !== null && day > progress.day) {
      return null;
    }
    return days.find((entry) => entry.day === day)?.points ?? 0;
  });
}

/** The target all members share, or null if targets differ or are not configured. */
export function commonTarget(rows: readonly ClanGamesRow[]): number | null {
  const targets = new Set(rows.map((row) => row.target));
  const [target] = targets;
  return targets.size === 1 ? (target ?? null) : null;
}

/** The status filter named by the URL's `status` parameter. */
export function parseStatusFilter(value: string | undefined): StatusFilter {
  return value === 'reached' || value === 'open' ? value : 'all';
}
