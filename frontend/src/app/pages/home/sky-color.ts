import { DOCUMENT, DestroyRef, Directive, afterRenderEffect, inject, signal } from '@angular/core';
import { TopBar } from '../../layout/top-bar';

/**
 * Colors the status bar of the phone like the sky of the scene, as long as the top bar is clear.
 * Browsers take the first matching `theme-color`, so an own element in front of those in index.html
 * is enough. Safari ignores it from iOS 26 on and takes the background of the body (_start.scss).
 */
@Directive({ selector: '[appSkyColor]' })
export class SkyColor {
  constructor() {
    const document = inject(DOCUMENT);
    const topBar = inject(TopBar);
    const destroyed = inject(DestroyRef);
    const root = document.documentElement;
    const meta = document.createElement('meta');
    meta.name = 'theme-color';
    const sky = signal('');

    afterRenderEffect((onCleanup) => {
      const read = () => {
        sky.set(getComputedStyle(root).getPropertyValue('--scene-sky').trim());
      };
      read();
      // The scene changes with the time of day and with the theme.
      const observer = new MutationObserver(read);
      observer.observe(root, { attributeFilter: ['data-scene', 'data-theme'] });
      onCleanup(() => {
        observer.disconnect();
      });
    });
    afterRenderEffect(() => {
      meta.content = sky();
      if (topBar.nameGone()) {
        meta.remove();
      } else {
        document.head.prepend(meta);
      }
    });
    destroyed.onDestroy(() => {
      meta.remove();
    });
  }
}
