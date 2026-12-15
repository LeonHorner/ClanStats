import AxeBuilder from '@axe-core/playwright';
import { expect, test } from '@playwright/test';

// Automated WCAG 2.2 AA checks of every page, in the light and the dark design.
const PAGES = [
  '/de/',
  '/de/clans/2PQ0LY',
  '/de/clans/2PQ0LY/clan-games',
  '/de/clans/2PQ0LY/wars',
  '/de/clans/2PQ0LY/war-league',
  '/de/clans/2PQ0LY/raid-weekends',
  '/de/clans/2PQ0LY/donations',
  '/de/clans/2PQ0LY/members',
  '/de/players/90LJQP',
  '/de/families/example',
  '/de/legal/imprint',
  '/en/clans/2PQ0LY/clan-games',
  '/de/clans/QQQQQQ',
];

for (const colorScheme of ['light', 'dark'] as const) {
  test.describe(`${colorScheme} design`, () => {
    test.use({ colorScheme });

    for (const path of PAGES) {
      test(`${path} meets WCAG 2.2 AA`, async ({ page }) => {
        await page.goto(path);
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
      });
    }
  });
}
