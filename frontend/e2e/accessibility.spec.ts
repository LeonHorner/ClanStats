import AxeBuilder from '@axe-core/playwright';
import { Page, expect, test } from '@playwright/test';
import { PAGES, openSettings, rememberVisits } from './pages';

// Automated WCAG 2.2 AA checks of every page, in the light and the dark design.

async function expectAccessible(page: Page): Promise<void> {
  await expect(page.getByRole('heading', { level: 1 })).toBeVisible();
  await expect(page.getByRole('status', { name: /Lädt|Loading/ })).toHaveCount(0);
  // The tab bar on phones stays at the bottom of the screen and covers the content that
  // scrolls by; axe would count a link under it as too small. Its own links are checked.
  await page.addStyleTag({ content: '.tabbar { position: static !important; }' });

  const results = await new AxeBuilder({ page })
    .withTags(['wcag2a', 'wcag2aa', 'wcag21a', 'wcag21aa', 'wcag22aa'])
    .analyze();

  expect(
    results.violations.map((violation) => ({
      rule: violation.id,
      impact: violation.impact,
      elements: violation.nodes.map((node) => node.target.join(' ')),
    })),
  ).toEqual([]);
}

for (const colorScheme of ['light', 'dark'] as const) {
  test.describe(`${colorScheme} design`, () => {
    test.use({ colorScheme });

    for (const path of PAGES) {
      test(`${path} meets WCAG 2.2 AA`, async ({ page }) => {
        await page.goto(path);
        await expectAccessible(page);
      });
    }

    test('the start page of a returning visitor meets WCAG 2.2 AA', async ({ page }) => {
      await rememberVisits(page);
      await page.goto('/de/');
      await expect(page.getByRole('region', { name: 'Letzte Suchen' })).toBeVisible();
      await expectAccessible(page);
    });

    test('the settings meet WCAG 2.2 AA', async ({ page }) => {
      await page.goto('/de/');
      await openSettings(page);
      await expectAccessible(page);
    });

    test('the search results meet WCAG 2.2 AA', async ({ page }) => {
      await page.goto('/de/');
      await page.getByLabel('Clan oder Spieler suchen').fill('er');
      await expect(page.getByRole('region', { name: 'Spieler' })).toBeVisible();
      await expectAccessible(page);
    });
  });
}
