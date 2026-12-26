import { Locator, expect, test } from '@playwright/test';
import { openSettings } from './pages';

// Main navigation of the German interface with the invented data of fake-router.mjs.

test('finds a clan on the start page and opens its pages from the sidebar', async ({
  page,
}, testInfo) => {
  test.skip(testInfo.project.name !== 'desktop', 'The sidebar is shown on desktops');
  await page.goto('/de/');
  await page.getByLabel('Clan oder Spieler suchen').fill('example c');
  await page.getByRole('link', { name: /Example Clan/ }).click();
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('Übersicht');

  const sidebar = page.getByRole('navigation', { name: 'Hauptnavigation' });
  for (const [link, heading] of [
    ['Clanspiele', 'Clanspiele'],
    ['Clankrieg', 'Clankrieg'],
    ['Clankriegsliga', 'Clankriegsliga'],
    ['Raid-Wochenenden', 'Raid-Wochenenden'],
    ['Spenden', 'Spenden'],
    ['Mitglieder', 'Mitglieder'],
    ['Clanfamilie', 'Example Family'],
  ] as const) {
    await sidebar.getByRole('link', { name: link, exact: true }).click();
    await expect(page.getByRole('heading', { level: 1 })).toHaveText(heading);
  }
});

test('opens the clan pages from the tab bar and switches the war views', async ({
  page,
}, testInfo) => {
  test.skip(testInfo.project.name !== 'phone', 'The tab bar is shown on phones');
  await page.goto('/de/clans/2PQ0LY');
  const tabs = page.getByRole('navigation', { name: 'Hauptnavigation' });

  await tabs.getByRole('link', { name: 'Clanspiele' }).click();
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('Clanspiele');

  await tabs.getByRole('link', { name: 'Krieg' }).click();
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('Clankrieg');
  const views = page.getByRole('navigation', { name: 'Kriegsansichten' });
  await views.getByRole('link', { name: 'Liga' }).click();
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('Clankriegsliga');
  await expect(tabs.getByRole('link', { name: 'Krieg' })).toHaveAttribute('aria-current', 'page');
  await views.getByRole('link', { name: 'Raids' }).click();
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('Raid-Wochenenden');
});

test('steps to the earlier Clan Games and filters the members', async ({ page }) => {
  await page.goto('/de/clans/2PQ0LY/clan-games');
  await expect(page.getByText('Tag 4 von 6')).toBeVisible();

  await page.getByRole('link', { name: 'Frühere Clanspiele' }).click();
  await expect(page).toHaveURL(/\/de\/clans\/2PQ0LY\/clan-games\/\d{4}-\d{2}$/);
  await expect(page.getByText(/^Beendet am/)).toBeVisible();

  await page.getByRole('link', { name: /^Offen/ }).click();
  await expect(page).toHaveURL(/status=open/);
  const members = page.getByRole('region', { name: 'Mitglieder' });
  await expect(members.getByRole('link', { name: 'Moosbart' }).first()).toBeVisible();
  await expect(members.getByRole('link', { name: 'Aurora' })).toHaveCount(0);
});

test('opens a player from the Clan Games and shows the late join', async ({ page }) => {
  await page.goto('/de/clans/2PQ0LY/clan-games');
  await page.getByRole('link', { name: 'Moosbart' }).first().click();

  await expect(page.getByRole('heading', { level: 1 })).toHaveText('Moosbart');
  await expect(
    page.getByText('an Tag 3 beigetreten · beim Beitritt noch 3 Tage 20 Std.'),
  ).toBeVisible();
});

test('opens a player by tag from the start page', async ({ page }) => {
  await page.goto('/de/');
  const field = page.getByLabel('Clan oder Spieler suchen');
  await field.fill('#90ljqp');
  await expect(page.getByRole('link', { name: /Moosbart/ })).toBeVisible();
  await field.press('Enter');

  await expect(page).toHaveURL(/\/de\/players\/90LJQP$/);
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('Moosbart');
});

test('shows visited clans and searches on the next visit until they are cleared', async ({
  page,
}) => {
  await page.goto('/de/');
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('ClanStats');
  await page.getByLabel('Clan oder Spieler suchen').fill('moos');
  await page.getByRole('link', { name: /Moosbart/ }).click();
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('Moosbart');
  await page.goto('/de/clans/2PQ0LY');
  await expect(page.getByText('Example Clan').first()).toBeVisible();

  await page.goto('/de/');
  const visited = page.getByRole('region', { name: 'Zuletzt besucht' });
  await expect(visited.getByRole('link', { name: 'Example Clan' })).toBeVisible();
  await expect(visited.getByText('9.650')).toBeVisible();
  const searches = page.getByRole('region', { name: 'Letzte Suchen' });
  await expect(searches.getByRole('link', { name: /Moosbart/ })).toBeVisible();

  await page.getByRole('button', { name: 'Leeren Zuletzt besucht' }).click();
  await expect(visited).toHaveCount(0);
  await expect(searches.getByRole('link', { name: /Moosbart/ })).toBeVisible();
  await page.getByRole('button', { name: 'Leeren Letzte Suchen' }).click();
  await expect(searches).toHaveCount(0);
  await expect(page.getByRole('link', { name: /Example Clan/ })).toBeVisible();
  await page.reload();
  await expect(page.getByRole('link', { name: /Example Clan/ })).toBeVisible();
  await expect(visited).toHaveCount(0);
});

test('switches to English on the same page', async ({ page }) => {
  await page.goto('/de/clans/2PQ0LY/clan-games');
  const settings = await openSettings(page);
  await settings.getByRole('link', { name: 'English' }).click();

  await expect(page).toHaveURL(/\/en\/clans\/2PQ0LY\/clan-games$/);
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('Clan Games');
});

test('finds a clan that is no longer followed and says so', async ({ page }) => {
  await page.goto('/de/');
  await page.getByLabel('Clan oder Spieler suchen').fill('former');
  await page.getByRole('link', { name: /Former Clan.*Wird nicht mehr verfolgt/ }).click();

  await expect(page).toHaveURL(/\/de\/clans\/YYLQ2$/);
  await expect(page.getByText('Wird nicht mehr verfolgt')).toBeVisible();
});

test('answers unknown clans with 404', async ({ page }) => {
  const response = await page.goto('/de/clans/QQQQQQ');

  expect(response?.status()).toBe(404);
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('Clan nicht gefunden');
});

test('shows the legal documents in the language of the page', async ({ page }) => {
  await page.goto('/de/legal/privacy');
  await expect(page.getByRole('heading', { level: 2 })).toHaveText('Beispiel-Datenschutzerklärung');

  await page.goto('/en/legal/privacy');
  await expect(page.getByRole('heading', { level: 2 })).toHaveText('Example privacy policy');
});

test('links the licenses of the code it ships', async ({ page }) => {
  await page.goto('/en/');
  const href = await page.getByRole('link', { name: 'Third-party licenses' }).getAttribute('href');

  const response = await page.request.get(href ?? '');

  expect(response.status()).toBe(200);
  expect(response.headers()['content-type']).toContain('text/plain');
  expect(await response.text()).toContain('@angular/core');
});

test('shows the running version and links its release notes', async ({ page }) => {
  await page.goto('/de/');

  await expect(page.getByRole('link', { name: 'Version 1.2.3' })).toHaveAttribute(
    'href',
    /\/releases\/tag\/v1\.2\.3$/,
  );
});

test('asks for feedback in the issue tracker', async ({ page }) => {
  await page.goto('/de/');

  await expect(
    page.getByRole('link', { name: 'Feedback geben oder Problem melden' }),
  ).toHaveAttribute('href', /\/issues\/new\?template=feedback\.yml$/);
});

test('finds a former member on the start page', async ({ page }) => {
  await page.goto('/');
  await page.getByLabel(/Clan oder Spieler suchen|Find a clan or player/).fill('wander');

  const player = page.getByRole('link', { name: /Wanderfalke/ });
  await expect(player).toContainText(/Ehemaliges Mitglied|Former member/);
  await expect(player).toHaveAttribute('href', /\/players\/C8Y2GQ$/);
});

/** Scrolls the field as far up as a phone does for its keyboard; returns how to read its place. */
async function scrollUp(field: Locator): Promise<() => Promise<number>> {
  await field.evaluate((element) => {
    window.scrollBy(0, element.getBoundingClientRect().top - 80);
  });
  return () => field.evaluate((element) => Math.round(element.getBoundingClientRect().top));
}

test('keeps the search field in place while the results change', async ({ page }) => {
  await page.goto('/de/');
  const field = page.getByLabel('Clan oder Spieler suchen');
  const top = await scrollUp(field);
  const before = await top();

  for (const [text, result] of [
    ['a', page.getByRole('link', { name: /Example Clan/ })],
    ['moos', page.getByRole('link', { name: /Moosbart/ })],
    ['moosx', page.getByRole('heading', { name: 'Nichts gefunden' })],
  ] as const) {
    await field.fill(text);
    await expect(result).toBeVisible();
    expect(await top()).toBe(before);
  }
});

test('keeps the member search in place while the results change', async ({ page }) => {
  // A full clan, so that the page is much longer before the search.
  await page.route('**/api/v1/clans/2PQ0LY/members', (route) =>
    route.fulfill({
      json: Array.from({ length: 50 }, (_, index) => ({
        name: 'Mitglied ' + String(index + 1),
        tag: '#2PQ' + String(index + 1),
        role: 'member',
        townHallLevel: 12,
        joinedAt: '2026-01-01T10:00:00Z',
      })),
    }),
  );
  // Without a fresh page load, the members come from the browser and not from the server.
  await page.goto('/de/clans/2PQ0LY');
  await page.locator('a[href$="/members"]:visible').first().click();
  const field = page.getByLabel('Mitglied suchen');
  await expect(page.getByRole('link', { name: /Mitglied 50/ })).toBeVisible();
  const top = await scrollUp(field);
  const before = await top();

  await field.fill('mitglied 50');
  await expect(page.getByRole('link', { name: /Mitglied \d/ })).toHaveCount(1);
  expect(await top()).toBe(before);
  await field.fill('mitglied 50x');
  await expect(page.getByText('Niemand gefunden')).toBeVisible();
  expect(await top()).toBe(before);
});
