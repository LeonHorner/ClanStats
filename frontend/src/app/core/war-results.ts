import { HistorySeries } from '../ui/history-chart';

/** Results of the ended wars in one period. */
export interface WarResults {
  readonly wins: number;
  readonly ties: number;
  readonly losses: number;
}

/** Victories, draws and defeats per period as stacked bars, so their sum is the number of wars. */
export function warResultSeries(periods: readonly WarResults[]): HistorySeries[] {
  const series = (name: string, tone: HistorySeries['tone'], key: keyof WarResults) => ({
    name,
    values: periods.map((period) => period[key]),
    kind: 'bar' as const,
    stack: 'results',
    tone,
  });
  return [
    series($localize`:@@family.wins:Victories`, 'good', 'wins'),
    series($localize`:@@warResults.ties:Draws`, 'neutral', 'ties'),
    series($localize`:@@overview.losses:Defeats`, 'bad', 'losses'),
  ];
}
