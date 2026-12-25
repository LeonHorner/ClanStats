import { ApiType } from '../../api/api';
import { attackSlots, attackSummary, warOutcome, warPhase, warRows } from './wars.logic';
import { testTag } from '../../testing/tags';

type Participant = ApiType<'WarParticipantResponse'>;
type War = ApiType<'WarResponse'>;

const war = (extra: Partial<War> = {}): War => ({
  attacksPerMember: 2,
  teamSize: 2,
  state: 'in_war',
  result: null,
  preparationStartTime: '2026-12-14T08:00:00Z',
  startTime: '2026-12-15T08:00:00Z',
  endTime: '2026-12-16T08:00:00Z',
  clan: { name: 'Example Clan', tag: '#2PQ0LY', stars: 3, destruction: 50, badgeUrl: null },
  opponent: { name: 'Rival Clan', tag: '#9QGRJC', stars: 0, destruction: 0, badgeUrl: null },
  league: null,
  ...extra,
});

const member = (
  name: string,
  side: string,
  mapPosition: number,
  attacks: Participant['attacks'] = [],
): Participant => ({
  name,
  tag: testTag(name),
  side,
  mapPosition,
  townHallLevel: 15,
  attacks,
});

const attack = (defenderTag: string, stars: number, destruction: number, order: number) => ({
  defenderTag,
  stars,
  destruction,
  order,
  durationSeconds: 120,
});

const RIESE = testTag('Riese');
const RIFF = testTag('Riff');
const AURORA = testTag('Aurora');

const participants = [
  member('Nordlicht', 'clan', 2, [attack(RIFF, 2, 64, 3)]),
  member('Aurora', 'clan', 1, [attack(RIESE, 1, 40, 2), attack(RIFF, 3, 100, 1)]),
  member('Riese', 'opponent', 1, [attack(AURORA, 2, 80, 4)]),
  member('Riff', 'opponent', 2),
];

describe('wars logic', () => {
  describe('warRows', () => {
    it('lists the clan side by map position with attacks in order', () => {
      const rows = warRows(participants, war());

      expect(rows.map((row) => [row.position, row.name])).toEqual([
        [1, 'Aurora'],
        [2, 'Nordlicht'],
      ]);
      expect(rows[0].slots).toEqual([
        { kind: 'used', stars: 3, destruction: 100, defenderPosition: 2 },
        { kind: 'used', stars: 1, destruction: 40, defenderPosition: 1 },
      ]);
    });

    it('marks unused attacks open while the war runs', () => {
      const [, row] = warRows(participants, war());

      expect(row.slots[1]).toEqual({
        kind: 'open',
        stars: 0,
        destruction: 0,
        defenderPosition: null,
      });
    });

    it('marks unused attacks missed after the war', () => {
      const [, row] = warRows(participants, war({ state: 'ended' }));

      expect(row.slots[1].kind).toBe('missed');
    });

    it('has no attacks in preparation', () => {
      const rows = warRows([member('Aurora', 'clan', 1)], war({ state: 'preparation' }));

      expect(rows[0].slots.map((slot) => slot.kind)).toEqual(['open', 'open']);
    });
  });

  describe('attackSummary', () => {
    it('counts the clan attacks used of all available', () => {
      expect(attackSummary(participants, war())).toEqual({ used: 3, total: 4 });
    });
  });

  describe('warPhase', () => {
    it('counts down to the battle day in preparation', () => {
      const phase = warPhase(war({ state: 'preparation' }), new Date('2026-12-15T02:00:00Z'));

      expect(phase).toEqual({ state: 'preparation', secondsLeft: 6 * 3600 });
    });

    it('counts down to the end on the battle day', () => {
      const phase = warPhase(war(), new Date('2026-12-15T20:30:00Z'));

      expect(phase).toEqual({ state: 'in_war', secondsLeft: 11.5 * 3600 });
    });

    it('has no countdown after the war or past its end', () => {
      expect(warPhase(war({ state: 'ended' }), new Date('2026-12-15T20:30:00Z'))).toEqual({
        state: 'ended',
        secondsLeft: null,
      });
      expect(warPhase(war(), new Date('2026-12-17T00:00:00Z')).secondsLeft).toBe(0);
    });
  });

  describe('warOutcome', () => {
    it('is the phase while the war is on and the result afterwards', () => {
      expect(warOutcome({ state: 'preparation', result: null })).toBe('preparation');
      expect(warOutcome({ state: 'in_war', result: null })).toBe('in_war');
      expect(warOutcome({ state: 'ended', result: 'win' })).toBe('win');
      expect(warOutcome({ state: 'ended', result: 'lose' })).toBe('lose');
      expect(warOutcome({ state: 'ended', result: 'tie' })).toBe('tie');
    });

    it('says only that the war ended when its result is unknown', () => {
      expect(warOutcome({ state: 'ended', result: null })).toBe('ended');
    });
  });

  describe('attackSlots', () => {
    it('lists used attacks in order, then the rest as open or missed', () => {
      const attacks = [attack(RIFF, 2, 70, 9), attack(RIESE, 3, 100, 4)];

      expect(attackSlots(attacks, 3, 'in_war').map((slot) => [slot.kind, slot.stars])).toEqual([
        ['used', 3],
        ['used', 2],
        ['open', 0],
      ]);
      expect(attackSlots([], 1, 'ended').map((slot) => slot.kind)).toEqual(['missed']);
    });

    it('names the attacked base when its position is known', () => {
      const [slot] = attackSlots([attack(RIFF, 2, 70, 1)], 1, 'ended', new Map([[RIFF, 7]]));

      expect(slot.defenderPosition).toBe(7);
    });
  });
});
