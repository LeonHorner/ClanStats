import { memberRows } from './members.logic';

const member = (name: string, tag: string, role: string) => ({
  name,
  tag,
  role,
  townHallLevel: 15,
  joinedAt: '2026-01-01T00:00:00Z',
});

const members = [
  member('Kiesel', '#P2Y8GR', 'elder'),
  member('Moosbart', '#90LJQP', 'member'),
  member('Bergfried', '#LQ9UVC', 'co_leader'),
  member('Aurora', '#8YQ2PL', 'leader'),
  member('Amsel', '#Q8RJ2C', 'elder'),
];

describe('members logic', () => {
  it('orders members by role, then by name', () => {
    expect(memberRows(members, '').map((row) => row.name)).toEqual([
      'Aurora',
      'Bergfried',
      'Amsel',
      'Kiesel',
      'Moosbart',
    ]);
  });

  it('finds members by part of the name, ignoring case', () => {
    expect(memberRows(members, ' mOOs ').map((row) => row.name)).toEqual(['Moosbart']);
  });

  it('puts unknown roles last', () => {
    expect(
      memberRows([member('Aal', '#2Y', 'guest'), member('Zorn', '#9Q', 'member')], '').map(
        (row) => row.name,
      ),
    ).toEqual(['Zorn', 'Aal']);
  });

  it('finds members by tag, with or without hash', () => {
    expect(memberRows(members, 'p2y8').map((row) => row.name)).toEqual(['Kiesel']);
    expect(memberRows(members, '#P2Y8GR').map((row) => row.name)).toEqual(['Kiesel']);
    expect(memberRows(members, 'y8gr').map((row) => row.name)).toEqual(['Kiesel']);
  });
});
