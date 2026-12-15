import { tagFromPath, tagPath } from './clan-tag';

describe('clan tags in URLs', () => {
  it('drops the # and writes the tag in upper case', () => {
    expect(tagPath('#2pq0ly')).toBe('2PQ0LY');
  });

  it('keeps a tag that has no #', () => {
    expect(tagPath('2PQ0LY')).toBe('2PQ0LY');
  });

  it('drops only a leading #', () => {
    expect(tagPath('2P#Q')).toBe('2P#Q');
  });

  it('restores the game tag from a URL', () => {
    expect(tagFromPath('2pq0ly')).toBe('#2PQ0LY');
  });
});
