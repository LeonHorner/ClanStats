import { ApiType } from '../../api/api';
import { clanLink } from '../../core/api-paths';
import { AttackSlot, attackSlots } from '../wars/wars.logic';

type PlayerWar = ApiType<'PlayerWarResponse'>;

export interface PlayerWarRow {
  /** Router path of the war's page. */
  readonly link: string;
  readonly opponent: string;
  readonly state: string;
  /** Result of an ended war, null before the end. */
  readonly result: string | null;
  readonly endTime: string;
  readonly slots: readonly AttackSlot[];
}

/** The wars of a player, newest first, each with the player's attacks. */
export function playerWarRows(wars: readonly PlayerWar[]): PlayerWarRow[] {
  return wars.map(({ war, attacks }) => ({
    link: clanLink(war.clan.tag, '/wars/' + war.preparationStartTime),
    opponent: war.opponent.name,
    state: war.state,
    result: war.state === 'ended' ? (war.result ?? null) : null,
    endTime: war.endTime,
    slots: attackSlots(attacks, war.attacksPerMember, war.state),
  }));
}
