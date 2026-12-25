import { DOCUMENT, Injectable, PLATFORM_ID, inject, isDevMode, signal } from '@angular/core';
import { isPlatformBrowser } from '@angular/common';
import { CLOCK } from './clock';
import { ScenePreference, parseScenePreference, sceneAt } from './scene.logic';

/** Storage key, also read by the inline script in index.html before the first paint. */
export const SCENE_STORAGE_KEY = 'clanstats-scene';

/**
 * Shows the scene of the start page by day or by night. By default the visitor's clock decides:
 * `data-scene` on the root element holds the time of day. Without the attribute the scene follows
 * the theme, which is also what the server renders.
 */
@Injectable({ providedIn: 'root' })
export class SceneService {
  private readonly document = inject(DOCUMENT);
  private readonly clock = inject(CLOCK);
  private readonly browser = isPlatformBrowser(inject(PLATFORM_ID));
  private readonly current = signal<ScenePreference>(this.stored());

  /** The current choice. */
  readonly preference = this.current.asReadonly();

  /** Applies and remembers a choice. */
  choose(preference: ScenePreference): void {
    this.current.set(preference);
    this.refresh();
    this.store(preference);
  }

  /** Shows the scene of the current time, for example when the visitor returns to an open tab. */
  refresh(): void {
    if (!this.browser) {
      return;
    }
    const root = this.document.documentElement;
    if (this.current() === 'theme') {
      root.removeAttribute('data-scene');
    } else {
      root.setAttribute('data-scene', sceneAt(this.clock().getHours()));
    }
  }

  private stored(): ScenePreference {
    if (!this.browser) {
      return 'clock';
    }
    try {
      return parseScenePreference(localStorage.getItem(SCENE_STORAGE_KEY));
    } catch {
      return 'clock';
    }
  }

  private store(preference: ScenePreference): void {
    if (!this.browser) {
      return;
    }
    try {
      if (preference === 'clock') {
        localStorage.removeItem(SCENE_STORAGE_KEY);
      } else {
        localStorage.setItem(SCENE_STORAGE_KEY, preference);
      }
    } catch (error: unknown) {
      // Storage can be disabled; the choice then lasts for this visit only.
      if (isDevMode()) {
        console.warn('Scene choice not stored', error);
      }
    }
  }
}
