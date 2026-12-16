import {
  AngularNodeAppEngine,
  createNodeRequestHandler,
  isMainModule,
  writeResponseToNodeResponse,
} from '@angular/ssr/node';
import express from 'express';
import { existsSync, readFileSync } from 'node:fs';
import { join } from 'node:path';
import { isLegalDocument, legalLanguage } from './app/core/legal-documents';
import { readLegalDocument } from './app/core/legal.server';

const browserDistFolder = join(import.meta.dirname, '../browser');
/**
 * License texts of the third-party code in the browser and server bundles, written by the
 * production build. Read once at startup; null when the build wrote none (development).
 */
const thirdPartyLicenses = readIfPresent(join(import.meta.dirname, '../3rdpartylicenses.txt'));

function readIfPresent(path: string): string | null {
  return existsSync(path) ? readFileSync(path, 'utf8') : null;
}

const app = express();
const angularApp = new AngularNodeAppEngine();

/**
 * Health check for the container runtime. Answered before Angular's host validation, so it also
 * works for requests to localhost that are not in NG_ALLOWED_HOSTS.
 */
app.get('/healthz', (_req, res) => {
  res.type('text/plain').send('ok');
});

/**
 * Legal documents of the installation (imprint, privacy policy, terms) from CLANSTATS_LEGAL_DIR,
 * for pages the browser renders without the server, in the language asked for (`?language=de`) if
 * the operator provides one. Opened directly, they run no scripts.
 */
app.get('/legal-content/:name', (req, res, next) => {
  const name = req.params.name;
  if (!isLegalDocument(name)) {
    res.sendStatus(404);
    return;
  }
  const language =
    typeof req.query['language'] === 'string' ? legalLanguage(req.query['language']) : null;
  readLegalDocument(name, language)
    .then((html) => {
      if (html === null) {
        res.sendStatus(404);
        return;
      }
      res
        .set({
          'Cache-Control': 'no-cache',
          'Content-Security-Policy': 'sandbox',
          'X-Content-Type-Options': 'nosniff',
        })
        .type('html')
        .send(html);
    })
    .catch(next);
});

/** The license texts of the third-party code that the application ships, linked in the footer. */
app.get('/third-party-licenses.txt', (_req, res) => {
  if (thirdPartyLicenses === null) {
    res.sendStatus(404);
    return;
  }
  res
    .set({ 'Cache-Control': 'no-cache', 'X-Content-Type-Options': 'nosniff' })
    .type('text/plain; charset=utf-8')
    .send(thirdPartyLicenses);
});

/**
 * Serve static files from /browser
 */
app.use(
  express.static(browserDistFolder, {
    maxAge: '1y',
    index: false,
    redirect: false,
  }),
);

/**
 * Handle all other requests by rendering the Angular application.
 */
app.use((req, res, next) => {
  angularApp
    .handle(req)
    .then(async (response) => {
      if (response) {
        await writeResponseToNodeResponse(response, res);
      } else {
        next();
      }
    })
    .catch(next);
});

/**
 * Start the server if this module is the main entry point, or it is ran via PM2.
 * The server listens on the port defined by the `PORT` environment variable, or defaults to 4000.
 */
if (isMainModule(import.meta.url) || process.env['pm_id']) {
  const port = Number(process.env['PORT'] ?? 4000);
  app.listen(port, (error) => {
    if (error) {
      throw error;
    }

    console.warn(`Node Express server listening on http://localhost:${String(port)}`);
  });
}

/**
 * Request handler used by the Angular CLI (for dev-server and during build) or Firebase Cloud Functions.
 */
export const reqHandler = createNodeRequestHandler(app);
