import { ApiType } from '../../api/api';
import {
  averagePoints,
  clanGamesRows,
  commonTarget,
  parseStatusFilter,
  dayValues,
  eventProgress,
  filterRows,
  statusCounts,
} from './clan-games.logic';
import { testTag } from '../../testing/tags';

type Result = ApiType<'ClanGamesResultResponse'>;

const result = (name: string, points: number, extra: Partial<Result> = {}): Result => ({
  name,
  tag: testTag(name),
  points,
  reachedCap: false,
  pointsInAllEvents: 9000,
  target: 1000,
  targetStatus: points >= 1000 ? 'reached' : 'in_progress',
  lateJoin: null,
  ...extra,
});

describe('Clan Games logic', () => {
  it('averages the points of all members, those without points too', () => {
    expect(averagePoints([{ points: 4000 }, { points: 0 }, { points: 1 }])).toBe(1334);
    expect(averagePoints([])).toBeNull();
  });

  describe('clanGamesRows', () => {
    it('ranks members by points, then by name', () => {
      const rows = clanGamesRows([result('Cy', 500), result('Al', 4000), result('Bo', 500)]);

      expect(rows.map((r) => [r.rank, r.name])).toEqual([
        [1, 'Al'],
        [2, 'Bo'],
        [3, 'Cy'],
      ]);
    });

    it('carries the target, status and late join', () => {
      const lateJoin = { day: 3, joinedAt: '2026-12-24T12:00:00Z', remainingSeconds: 331_200 };
      const [row] = clanGamesRows([result('Al', 550, { lateJoin })]);

      expect(row).toEqual({
        rank: 1,
        name: 'Al',
        tag: testTag('Al'),
        points: 550,
        pointsInAllEvents: 9000,
        target: 1000,
        status: 'in_progress',
        percent: 55,
        lateJoin,
      });
    });

    it('caps the share of the target at 100', () => {
      expect(clanGamesRows([result('Al', 4000)])[0].percent).toBe(100);
    });

    it('has no share and no status without a target', () => {
      const [row] = clanGamesRows([result('Al', 300, { target: null, targetStatus: null })]);

      expect(row.percent).toBeNull();
      expect(row.status).toBeNull();
    });

    it('treats a missing target like none', () => {
      const [row] = clanGamesRows([
        { name: 'Al', tag: testTag('Al'), points: 10, pointsInAllEvents: 10, reachedCap: false },
      ]);

      expect([row.target, row.status, row.lateJoin]).toEqual([null, null, null]);
    });
  });

  describe('filterRows and statusCounts', () => {
    const rows = clanGamesRows([
      result('Al', 1200),
      result('Bo', 300),
      result('Cy', 100, { targetStatus: 'missed' }),
      result('Di', 50, { target: null, targetStatus: null }),
    ]);

    it('keeps everyone for "all"', () => {
      expect(filterRows(rows, 'all').length).toBe(4);
    });

    it('keeps those who reached the target', () => {
      expect(filterRows(rows, 'reached').map((r) => r.name)).toEqual(['Al']);
    });

    it('keeps those still on the way or who missed it as open', () => {
      expect(filterRows(rows, 'open').map((r) => r.name)).toEqual(['Bo', 'Cy']);
    });

    it('counts each status', () => {
      expect(statusCounts(rows)).toEqual({ reached: 1, inProgress: 1, missed: 1 });
    });
  });

  describe('eventProgress', () => {
    const start = '2026-12-22T08:00:00Z';
    const end = '2026-12-28T08:00:00Z';

    it('is on day 1 at the start', () => {
      expect(eventProgress(start, end, new Date(start))).toEqual({
        running: true,
        day: 1,
        days: 6,
      });
    });

    it('counts full days since the start', () => {
      expect(eventProgress(start, end, new Date('2026-12-25T07:59:59Z')).day).toBe(3);
      expect(eventProgress(start, end, new Date('2026-12-25T08:00:00Z')).day).toBe(4);
    });

    it('has ended at the end', () => {
      expect(eventProgress(start, end, new Date(end))).toEqual({
        running: false,
        day: null,
        days: 6,
      });
    });

    it('has not started before the start', () => {
      expect(eventProgress(start, end, new Date('2026-12-22T07:59:59Z')).running).toBe(false);
    });

    it('counts a partial last day as a day', () => {
      expect(eventProgress(start, '2026-12-28T09:00:00Z', new Date(start)).days).toBe(7);
    });
  });

  describe('dayValues', () => {
    const days = [
      { day: 1, points: 4650 },
      { day: 2, points: 4250 },
      { day: 4, points: 2450 },
    ];

    it('shows every day of an ended event, missing days as 0', () => {
      expect(dayValues(days, { running: false, day: null, days: 6 })).toEqual([
        4650, 4250, 0, 2450, 0, 0,
      ]);
    });

    it('leaves the days after today open while the event runs', () => {
      expect(dayValues(days, { running: true, day: 4, days: 6 })).toEqual([
        4650,
        4250,
        0,
        2450,
        null,
        null,
      ]);
    });
  });

  describe('commonTarget', () => {
    it('is the target all members share', () => {
      expect(commonTarget(clanGamesRows([result('Al', 1), result('Bo', 2)]))).toBe(1000);
    });

    it('is null when targets differ or are missing', () => {
      expect(
        commonTarget(clanGamesRows([result('Al', 1), result('Bo', 2, { target: 1500 })])),
      ).toBeNull();
      expect(commonTarget(clanGamesRows([result('Al', 1, { target: null })]))).toBeNull();
      expect(commonTarget([])).toBeNull();
    });
  });

  describe('parseStatusFilter', () => {
    it('reads the filters of the URL', () => {
      expect(parseStatusFilter('reached')).toBe('reached');
      expect(parseStatusFilter('open')).toBe('open');
    });

    it('shows everyone for a missing or unknown filter', () => {
      expect(parseStatusFilter(undefined)).toBe('all');
      expect(parseStatusFilter('missed')).toBe('all');
    });
  });
});
