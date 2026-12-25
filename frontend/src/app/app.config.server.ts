import {
  mergeApplicationConfig,
  ApplicationConfig,
  REQUEST,
  TransferState,
  inject,
} from '@angular/core';
import { HTTP_TRANSFER_CACHE_ORIGIN_MAP } from '@angular/common/http';
import { provideServerRendering, withRoutes } from '@angular/ssr';
import { appConfig } from './app.config';
import { serverRoutes } from './app.routes.server';
import { API_BASE_URL } from './core/api-base';
import { withoutTrailingSlashes } from './core/api-paths';
import { LegalSource } from './core/legal';
import { FileLegalSource } from './core/legal.server';
import { appVersion } from './core/app-version';
import { RUNNING_VERSION, RUNNING_VERSION_STATE } from './core/running-version';

/** The backend's internal address, used while rendering on the server. */
const apiUrl = withoutTrailingSlashes(process.env['CLANSTATS_API_URL'] ?? 'http://localhost:8080');

const serverConfig: ApplicationConfig = {
  providers: [
    provideServerRendering(withRoutes(serverRoutes)),
    { provide: API_BASE_URL, useValue: apiUrl },
    { provide: LegalSource, useClass: FileLegalSource },
    {
      provide: RUNNING_VERSION,
      useFactory: () => {
        const version = appVersion(
          process.env['CLANSTATS_VERSION'],
          process.env['CLANSTATS_REVISION'],
        );
        inject(TransferState).set(RUNNING_VERSION_STATE, version);
        return version;
      },
    },
    {
      // Responses fetched from the backend on the server are handed to the browser, which asks
      // for the same data under the page's own origin.
      provide: HTTP_TRANSFER_CACHE_ORIGIN_MAP,
      useFactory: (): Record<string, string> => {
        const request = inject(REQUEST, { optional: true });
        return request ? { [new URL(apiUrl).origin]: new URL(request.url).origin } : {};
      },
    },
  ],
};

export const config = mergeApplicationConfig(appConfig, serverConfig);
