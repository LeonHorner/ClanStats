import { clanApi, clanLink, playerApi, playerLink, withoutTrailingSlashes } from './api-paths';

describe('api paths', () => {
  it('builds API paths without the hash of the tag', () => {
    expect(clanApi('#2pq0ly')).toBe('/api/v1/clans/2PQ0LY');
    expect(clanApi('#2PQ0LY', '/members')).toBe('/api/v1/clans/2PQ0LY/members');
    expect(playerApi('#8yq2pl', '/wars')).toBe('/api/v1/players/8YQ2PL/wars');
    expect(playerApi('8YQ2PL')).toBe('/api/v1/players/8YQ2PL');
  });

  it('escapes characters that are not part of a tag', () => {
    expect(clanApi('#A/B')).toBe('/api/v1/clans/A%2FB');
  });

  it('builds router paths without the hash of the tag', () => {
    expect(clanLink('#2PQ0LY')).toBe('/clans/2PQ0LY');
    expect(clanLink('#2PQ0LY', '/wars')).toBe('/clans/2PQ0LY/wars');
    expect(playerLink('#8YQ2PL')).toBe('/players/8YQ2PL');
  });

  it('removes trailing slashes and keeps the others', () => {
    expect(withoutTrailingSlashes('http://backend:8080///')).toBe('http://backend:8080');
    expect(withoutTrailingSlashes('/clans/2PQ0LY/')).toBe('/clans/2PQ0LY');
    expect(withoutTrailingSlashes('/')).toBe('');
    expect(withoutTrailingSlashes('/clans')).toBe('/clans');
  });

  it('handles a long run of slashes inside a path', () => {
    const path = '/'.repeat(100_000) + 'clans';

    expect(withoutTrailingSlashes(path)).toBe(path);
  });
});
