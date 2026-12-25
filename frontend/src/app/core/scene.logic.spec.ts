import { describe, expect, it } from 'vitest';
import { parseScenePreference, sceneAt } from './scene.logic';

describe('sceneAt', () => {
  it.each([
    [0, 'night'],
    [6, 'night'],
    [7, 'day'],
    [18, 'day'],
    [19, 'night'],
    [23, 'night'],
  ] as const)("shows at %i o'clock the %s", (hour, scene) => {
    expect(sceneAt(hour)).toBe(scene);
  });
});

describe('parseScenePreference', () => {
  it.each([
    ['theme', 'theme'],
    ['clock', 'clock'],
    ['moon', 'clock'],
    [null, 'clock'],
  ] as const)('reads %s as %s', (stored, preference) => {
    expect(parseScenePreference(stored)).toBe(preference);
  });
});
