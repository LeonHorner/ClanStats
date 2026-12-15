import { findPeriod, monthKey, neighbors, periodAt, splitDuration } from './periods';

describe('periods', () => {
  it('keys a timestamp by its UTC month', () => {
    expect(monthKey('2026-12-22T08:00:00Z')).toBe('2026-12');
  });

  describe('splitDuration', () => {
    it('splits seconds into days and hours', () => {
      expect(splitDuration(331_200)).toEqual({ days: 3, hours: 20 });
    });

    it('rounds down to the full hour', () => {
      expect(splitDuration(3599)).toEqual({ days: 0, hours: 0 });
      expect(splitDuration(3600)).toEqual({ days: 0, hours: 1 });
      expect(splitDuration(86_400)).toEqual({ days: 1, hours: 0 });
    });

    it('treats a negative duration as none', () => {
      expect(splitDuration(-5)).toEqual({ days: 0, hours: 0 });
    });
  });

  describe('neighbors', () => {
    const items = ['2026-12', '2026-11', '2026-10'];
    const link = (item: string) => '/x/' + item;

    it('links the newest item to the older one only', () => {
      expect(neighbors(items, 0, link)).toEqual({ previous: '/x/2026-11', next: null });
    });

    it('links an item in the middle both ways', () => {
      expect(neighbors(items, 1, link)).toEqual({ previous: '/x/2026-10', next: '/x/2026-12' });
    });

    it('links the oldest item to the newer one only', () => {
      expect(neighbors(items, 2, link)).toEqual({ previous: null, next: '/x/2026-11' });
    });

    it('links nothing for an item that is not in the list', () => {
      expect(neighbors(items, -1, link)).toEqual({ previous: null, next: null });
    });
  });
});

describe('findPeriod', () => {
  const items = [{ key: 'c' }, { key: 'b' }, { key: 'a' }];
  const keyOf = (item: { key: string }) => item.key;

  it('picks the newest period without a key', () => {
    expect(findPeriod(items, null, keyOf)).toBe(0);
  });

  it('picks the period with the key', () => {
    expect(findPeriod(items, 'a', keyOf)).toBe(2);
  });

  it('finds nothing for an unknown key or without periods', () => {
    expect(findPeriod(items, 'x', keyOf)).toBe(-1);
    expect(findPeriod([], null, keyOf)).toBe(-1);
  });
});

describe('periodAt', () => {
  it('is the period at an index, or null when none was found', () => {
    expect(periodAt(['b', 'a'], 0)).toBe('b');
    expect(periodAt(['b', 'a'], 1)).toBe('a');
    expect(periodAt(['b', 'a'], -1)).toBeNull();
  });
});
