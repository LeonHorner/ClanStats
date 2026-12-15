import { ApiType } from '../../api/api';
import { monthKey } from '../../core/periods';

type War = ApiType<'WarResponse'>;

export interface MonthResults {
  /** Calendar month of the wars' preparation start, `YYYY-MM`. */
  readonly month: string;
  readonly wins: number;
  readonly losses: number;
  readonly ties: number;
}

/** Results of the ended wars per month, oldest month first. */
export function warResultsByMonth(wars: readonly War[]): MonthResults[] {
  const months = new Map<string, { wins: number; losses: number; ties: number }>();
  for (const war of wars) {
    if (war.state !== 'ended') {
      continue;
    }
    const month = monthKey(war.preparationStartTime);
    const results = months.get(month) ?? { wins: 0, losses: 0, ties: 0 };
    months.set(month, {
      wins: results.wins + (war.result === 'win' ? 1 : 0),
      losses: results.losses + (war.result === 'lose' ? 1 : 0),
      ties: results.ties + (war.result === 'tie' ? 1 : 0),
    });
  }
  return [...months.entries()]
    .map(([month, results]) => ({ month, ...results }))
    .sort((a, b) => a.month.localeCompare(b.month));
}
