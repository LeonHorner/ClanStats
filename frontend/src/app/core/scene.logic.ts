/** What decides whether the scene of the start page shows day or night: the time or the theme. */
export type ScenePreference = 'clock' | 'theme';

/** The day in the scene, in hours of the visitor's clock. Also in the inline script in index.html. */
const DAY_STARTS = 7;
const DAY_ENDS = 19;

/** The time of day the scene shows at an hour (0 to 23) of the visitor's clock. */
export function sceneAt(hour: number): 'day' | 'night' {
  return hour >= DAY_STARTS && hour < DAY_ENDS ? 'day' : 'night';
}

/** The stored choice. Everything unknown follows the clock, which is the default. */
export function parseScenePreference(stored: string | null): ScenePreference {
  return stored === 'theme' ? 'theme' : 'clock';
}
