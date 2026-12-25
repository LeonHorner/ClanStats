import { ApiType } from '../../api/api';

type Participant = ApiType<'WarParticipantResponse'>;
type War = ApiType<'WarResponse'>;

/** One attack of a member: used, still open, or missed after the war ended. */
export interface AttackSlot {
  readonly kind: 'used' | 'open' | 'missed';
  readonly stars: number;
  readonly destruction: number;
  /** Map position of the attacked base. */
  readonly defenderPosition: number | null;
}

export interface WarRow {
  readonly position: number;
  readonly name: string;
  readonly tag: string;
  readonly slots: readonly AttackSlot[];
}

export interface WarPhase {
  readonly state: 'preparation' | 'in_war' | 'ended';
  /** Seconds until the battle day (preparation) or until the end (battle day). */
  readonly secondsLeft: number | null;
}

/** The clan's members in a war by map position, each with all attacks they have. */
export function warRows(participants: readonly Participant[], war: War): WarRow[] {
  const positions = new Map(
    participants
      .filter((participant) => participant.side === 'opponent')
      .map((participant) => [participant.tag, participant.mapPosition]),
  );
  return participants
    .filter((participant) => participant.side === 'clan')
    .sort((a, b) => a.mapPosition - b.mapPosition)
    .map((participant) => ({
      position: participant.mapPosition,
      name: participant.name,
      tag: participant.tag,
      slots: attackSlots(participant.attacks, war.attacksPerMember, war.state, positions),
    }));
}

/** Attacks the clan used, of all it has. */
export function attackSummary(
  participants: readonly Participant[],
  war: War,
): { used: number; total: number } {
  const clan = participants.filter((participant) => participant.side === 'clan');
  return {
    used: clan.reduce((sum, participant) => sum + participant.attacks.length, 0),
    total: war.teamSize * war.attacksPerMember,
  };
}

/** What to call a war: its phase while it is on, its result once it ended and the result is known. */
export type WarOutcome = 'preparation' | 'in_war' | 'win' | 'lose' | 'tie' | 'ended';

export function warOutcome(war: Pick<War, 'state' | 'result'>): WarOutcome {
  if (war.state === 'preparation' || war.state === 'in_war') {
    return war.state;
  }
  return war.result === 'win' || war.result === 'lose' || war.result === 'tie'
    ? war.result
    : 'ended';
}

/** The phase of a war at a time and how long it lasts. */
export function warPhase(war: War, now: Date): WarPhase {
  const until = (timestamp: string) =>
    Math.max(0, Math.round((Date.parse(timestamp) - now.getTime()) / 1000));
  switch (war.state) {
    case 'preparation':
      return { state: 'preparation', secondsLeft: until(war.startTime) };
    case 'in_war':
      return { state: 'in_war', secondsLeft: until(war.endTime) };
    default:
      return { state: 'ended', secondsLeft: null };
  }
}

/**
 * A member's attacks in a war: the used ones in order, then the rest of the attacks the member
 * has, open while the war runs and missed after it ended.
 */
export function attackSlots(
  attacks: Participant['attacks'],
  attacksPerMember: number,
  state: string,
  defenderPositions: ReadonlyMap<string, number> = new Map(),
): AttackSlot[] {
  const used = [...attacks]
    .sort((a, b) => a.order - b.order)
    .map<AttackSlot>((attack) => ({
      kind: 'used',
      stars: attack.stars,
      destruction: attack.destruction,
      defenderPosition: defenderPositions.get(attack.defenderTag) ?? null,
    }));
  const unused: AttackSlot = {
    kind: state === 'ended' ? 'missed' : 'open',
    stars: 0,
    destruction: 0,
    defenderPosition: null,
  };
  return [
    ...used,
    ...Array.from({ length: Math.max(0, attacksPerMember - used.length) }, () => unused),
  ];
}
