import { DEFAULT_SORT, memberRows, nextSort } from './members.logic';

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

  it('sorts by donations, most first, and by name among equals', () => {
    const donated = new Map([
      ['#P2Y8GR', 500],
      ['#90LJQP', 1200],
      ['#Q8RJ2C', 500],
    ]);

    expect(
      memberRows(members, '', { key: 'donated', descending: true }, donated).map((row) => row.name),
    ).toEqual(['Moosbart', 'Amsel', 'Kiesel', 'Aurora', 'Bergfried']);
    expect(
      memberRows(members, '', { key: 'donated', descending: false }, donated).map(
        (row) => row.name,
      ),
    ).toEqual(['Aurora', 'Bergfried', 'Amsel', 'Kiesel', 'Moosbart']);
  });

  it('sorts by name, Town Hall level and the day members joined', () => {
    const rows = [
      {
        ...member('Kiesel', '#P2Y8GR', 'elder'),
        townHallLevel: 12,
        joinedAt: '2026-05-01T00:00:00Z',
      },
      {
        ...member('Aurora', '#8YQ2PL', 'leader'),
        townHallLevel: 16,
        joinedAt: '2025-02-01T00:00:00Z',
      },
      {
        ...member('Moosbart', '#90LJQP', 'member'),
        townHallLevel: 14,
        joinedAt: '2026-11-01T00:00:00Z',
      },
    ];
    const names = (key: 'name' | 'townHall' | 'joined', descending: boolean) =>
      memberRows(rows, '', { key, descending }).map((row) => row.name);

    expect(names('name', false)).toEqual(['Aurora', 'Kiesel', 'Moosbart']);
    expect(names('townHall', true)).toEqual(['Aurora', 'Moosbart', 'Kiesel']);
    expect(names('joined', false)).toEqual(['Aurora', 'Kiesel', 'Moosbart']);
  });

  it('sorts a new column the useful way round and reverses it on a second click', () => {
    expect(DEFAULT_SORT).toEqual({ key: 'role', descending: false });
    expect(nextSort(DEFAULT_SORT, 'donated')).toEqual({ key: 'donated', descending: true });
    expect(nextSort(DEFAULT_SORT, 'townHall')).toEqual({ key: 'townHall', descending: true });
    expect(nextSort(DEFAULT_SORT, 'name')).toEqual({ key: 'name', descending: false });
    expect(nextSort(DEFAULT_SORT, 'joined')).toEqual({ key: 'joined', descending: false });
    expect(nextSort({ key: 'donated', descending: true }, 'donated')).toEqual({
      key: 'donated',
      descending: false,
    });
    expect(nextSort(DEFAULT_SORT, 'role')).toEqual({ key: 'role', descending: true });
  });
});
