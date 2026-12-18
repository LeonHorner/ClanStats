import { expect, test } from '@playwright/test';
import { PAGES } from './pages';

// WCAG 1.4.10 Reflow: at 320 CSS pixels, the width of a phone at 400 % zoom, no page may
// scroll sideways. Tables and charts that need more room scroll inside their own card.
test.use({ viewport: { width: 320, height: 640 } });

for (const path of PAGES) {
  test(`${path} fits a 320 px wide screen`, async ({ page }) => {
    await page.goto(path);
    await expect(page.getByRole('heading', { level: 1 })).toBeVisible();
    await expect(page.getByRole('status', { name: /Lädt|Loading/ })).toHaveCount(0);

    const overflow = await page.evaluate(
      () => document.documentElement.scrollWidth - document.documentElement.clientWidth,
    );

    expect(overflow).toBe(0);
  });
}
