import {
  AngularNodeAppEngine,
  createNodeRequestHandler,
  isMainModule,
  writeResponseToNodeResponse,
} from '@angular/ssr/node';
import express from 'express';
import { join } from 'node:path';
import { isLegalDocument } from './app/core/legal';
import { readLegalDocument } from './app/core/legal.server';

const browserDistFolder = join(import.meta.dirname, '../browser');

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
 * for pages the browser renders without the server. Opened directly, they run no scripts.
 */
app.get('/legal-content/:name', (req, res, next) => {
  const name = req.params.name;
  if (!isLegalDocument(name)) {
    res.sendStatus(404);
    return;
  }
  readLegalDocument(name)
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
