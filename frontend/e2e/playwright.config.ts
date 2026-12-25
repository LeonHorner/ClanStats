import { defineConfig, devices } from '@playwright/test';

// End-to-end tests of the production build (`npm run build` first): the server-side rendering
// server behind fake-router.mjs, which plays the installation's router with invented data.
const ROUTER = 'http://localhost:4310';

export default defineConfig({
  testDir: '.',
  outputDir: '../test-results',
  fullyParallel: true,
  forbidOnly: !!process.env['CI'],
  reporter: process.env['CI']
    ? [['list'], ['html', { open: 'never', outputFolder: '../reports/e2e' }]]
    : 'list',
  use: { baseURL: ROUTER, trace: 'off', serviceWorkers: 'block' },
  projects: [
    {
      name: 'desktop',
      use: { ...devices['Desktop Chrome'], viewport: { width: 1440, height: 1000 } },
    },
    { name: 'phone', use: { ...devices['Pixel 7'] } },
  ],
  webServer: [
    {
      command: 'node dist/frontend/server/server.mjs',
      cwd: '..',
      url: 'http://localhost:4311/healthz',
      reuseExistingServer: !process.env['CI'],
      env: {
        PORT: '4311',
        NG_ALLOWED_HOSTS: 'localhost',
        CLANSTATS_API_URL: ROUTER,
        CLANSTATS_LEGAL_DIR: 'e2e/legal',
        CLANSTATS_VERSION: '1.2.3',
      },
    },
    {
      command: 'node e2e/fake-router.mjs',
      cwd: '..',
      url: ROUTER + '/healthz',
      reuseExistingServer: !process.env['CI'],
      env: { PORT: '4310', RENDERER_URL: 'http://localhost:4311' },
    },
  ],
});
