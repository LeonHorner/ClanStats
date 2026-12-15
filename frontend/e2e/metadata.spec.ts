import { expect, test } from '@playwright/test';

// Pages carry their metadata in the HTML rendered on the server, for link previews.

test('a clan page describes the clan in its HTML', async ({ request }) => {
  const html = await (await request.get('/de/clans/2PQ0LY/clan-games')).text();

  expect(html).toContain('<title>Clanspiele · Example Clan · ClanStats</title>');
  expect(html).toMatch(
    /<meta property="og:title" content="Clanspiele · Example Clan · ClanStats">/,
  );
  expect(html).toMatch(/<meta name="description" content="Clanspiele von Example Clan \(#2PQ0LY\)/);
  expect(html).toMatch(
    /<meta property="og:image" content="http:\/\/localhost:4310\/de\/icons\/icon-512\.png">/,
  );
  expect(html).toContain('hreflang="en" href="http://localhost:4310/en/clans/2PQ0LY/clan-games"');
});

test('a player page names the player and the clan', async ({ request }) => {
  const html = await (await request.get('/de/players/90LJQP')).text();

  expect(html).toContain('<title>Moosbart · ClanStats</title>');
  expect(html).toMatch(
    /<meta name="description" content="[^"]*Moosbart \(#90LJQP\) in Example Clan/,
  );
});

test('the application can be installed', async ({ request }) => {
  const manifest = (await (await request.get('/de/manifest.webmanifest')).json()) as {
    name: string;
    icons: { purpose: string }[];
  };

  expect(manifest.name).toBe('ClanStats');
  expect(manifest.icons.map((icon) => icon.purpose)).toContain('maskable');
  expect((await request.get('/de/ngsw.json')).ok()).toBe(true);
});

test.describe('with the service worker', () => {
  test.use({ serviceWorkers: 'allow' });

  test('registers the service worker for the language', async ({ page }) => {
    await page.goto('/de/');

    const scope = await page.evaluate(async () => (await navigator.serviceWorker.ready).scope);

    expect(scope).toBe('http://localhost:4310/de/');
  });
});
