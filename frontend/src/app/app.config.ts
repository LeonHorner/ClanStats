import {
  ApplicationConfig,
  DOCUMENT,
  inject,
  provideBrowserGlobalErrorListeners,
  isDevMode,
} from '@angular/core';
import {
  TitleStrategy,
  provideRouter,
  withComponentInputBinding,
  withInMemoryScrolling,
} from '@angular/router';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import {
  provideClientHydration,
  withEventReplay,
  withHttpTransferCacheOptions,
  withI18nSupport,
} from '@angular/platform-browser';
import { routes } from './app.routes';
import { API_BASE_URL, apiBaseInterceptor } from './core/api-base';
import { PageTitleStrategy } from './core/page-meta';
import { provideServiceWorker } from '@angular/service-worker';

export const appConfig: ApplicationConfig = {
  providers: [
    provideBrowserGlobalErrorListeners(),
    provideRouter(
      routes,
      withComponentInputBinding(),
      withInMemoryScrolling({ scrollPositionRestoration: 'enabled' }),
    ),
    provideHttpClient(withInterceptors([apiBaseInterceptor])),
    // Without the support for i18n blocks Angular builds every translated part of the page again
    // instead of taking over what the server rendered, and the page is empty for a moment.
    provideClientHydration(withI18nSupport(), withEventReplay(), withHttpTransferCacheOptions({})),
    { provide: API_BASE_URL, useFactory: () => inject(DOCUMENT).location.origin },
    { provide: TitleStrategy, useClass: PageTitleStrategy },
    // Registers once the application is stable, at the latest after 30 seconds, so that the
    // download of the cache does not compete with the first page.
    // eslint-disable-next-line @typescript-eslint/no-unsafe-class-instance-assignment -- Angular's documented options object
    provideServiceWorker('ngsw-worker.js', {
      enabled: !isDevMode(),
      registrationStrategy: 'registerWhenStable:30000',
    }),
  ],
};
