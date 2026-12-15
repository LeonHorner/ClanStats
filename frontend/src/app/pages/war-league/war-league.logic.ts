import { ApiType } from '../../api/api';

type War = ApiType<'WarResponse'>;
type Member = ApiType<'LeagueMemberResponse'>;

export interface LeagueRow {
  readonly rank: number;
  readonly name: string;
  readonly tag: string;
  readonly stars: number;
  readonly attacks: number;
  readonly wars: number;
  readonly missedAttacks: number;
}

export interface LeagueRound {
  readonly round: number;
  readonly opponent: string;
  readonly stars: number;
  readonly opponentStars: number;
  readonly result: string | null;
  readonly state: string;
  /** The war's preparation start, its key in URLs. */
  readonly key: string;
}

/** Members of a league season, ranked by stars, then destruction, then name. */
export function leagueRows(members: readonly Member[]): LeagueRow[] {
  return [...members]
    .sort(
      (a, b) => b.stars - a.stars || b.destruction - a.destruction || a.name.localeCompare(b.name),
    )
    .map((member, index) => ({
      rank: index + 1,
      name: member.name,
      tag: member.tag,
      stars: member.stars,
      attacks: member.attacks,
      wars: member.wars,
      missedAttacks: member.missedAttacks,
    }));
}

/** The wars of a league season in the order of their rounds. */
export function leagueRounds(wars: readonly War[]): LeagueRound[] {
  return wars
    .map((war) => ({
      round: war.league?.round ?? 0,
      opponent: war.opponent.name,
      stars: war.clan.stars,
      opponentStars: war.opponent.stars,
      result: war.result ?? null,
      state: war.state,
      key: war.preparationStartTime,
    }))
    .sort((a, b) => a.round - b.round);
}
