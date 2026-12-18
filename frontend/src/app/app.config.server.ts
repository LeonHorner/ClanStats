import { mergeApplicationConfig, ApplicationConfig, REQUEST, inject } from '@angular/core';
import { HTTP_TRANSFER_CACHE_ORIGIN_MAP } from '@angular/common/http';
import { provideServerRendering, withRoutes } from '@angular/ssr';
import { appConfig } from './app.config';
import { serverRoutes } from './app.routes.server';
import { API_BASE_URL } from './core/api-base';
import { withoutTrailingSlashes } from './core/api-paths';
import { LegalSource } from './core/legal';
import { FileLegalSource } from './core/legal.server';

/** The backend's internal address, used while rendering on the server. */
const apiUrl = withoutTrailingSlashes(process.env['CLANSTATS_API_URL'] ?? 'http://localhost:8080');

const serverConfig: ApplicationConfig = {
  providers: [
    provideServerRendering(withRoutes(serverRoutes)),
    { provide: API_BASE_URL, useValue: apiUrl },
    { provide: LegalSource, useClass: FileLegalSource },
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
