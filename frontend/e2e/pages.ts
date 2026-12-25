import { Locator, Page, expect } from '@playwright/test';

// Every page of the application, with the invented data of fake-router.mjs.
export const PAGES = [
  '/de/',
  '/de/clans/2PQ0LY',
  '/de/clans/2PQ0LY/clan-games',
  '/de/clans/2PQ0LY/wars',
  '/de/clans/2PQ0LY/war-league',
  '/de/clans/2PQ0LY/raid-weekends',
  '/de/clans/2PQ0LY/donations',
  '/de/clans/2PQ0LY/members',
  '/de/clans/YYLQ2',
  '/de/clans/YYLQ2/members',
  '/de/players/90LJQP',
  '/de/families/example',
  '/de/legal/imprint',
  '/de/legal/privacy',
  '/en/clans/2PQ0LY/clan-games',
  '/de/clans/QQQQQQ',
];

/** Makes the browser a returning visitor's, with visited clans and searches. */
export async function rememberVisits(page: Page): Promise<void> {
  await page.addInitScript(() => {
    localStorage.setItem(
      'clanstats-history',
      JSON.stringify({
        clans: ['#2PQ0LY', '#YYLQ2'],
        searches: [
          { kind: 'player', tag: '#90LJQP', name: 'Moosbart' },
          { kind: 'player', tag: '#8YQ2PL', name: 'Aurora' },
          { kind: 'player', tag: '#LQ9UVC', name: 'Bergfried' },
          { kind: 'player', tag: '#C8Y2GQ', name: 'Wanderfalke' },
        ],
      }),
    );
  });
}

/** Opens the settings and waits until they are in place. */
export async function openSettings(page: Page): Promise<Locator> {
  await page.getByRole('button', { name: 'Einstellungen', exact: true }).click();
  const panel = page.getByRole('region', { name: 'Einstellungen' });
  await expect(panel).toBeVisible();
  // The panel slides in.
  await panel.evaluate((element) =>
    Promise.all(element.getAnimations().map((animation) => animation.finished)),
  );
  return panel;
}
