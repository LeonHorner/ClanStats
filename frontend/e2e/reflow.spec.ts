import { expect, test } from '@playwright/test';
import { PAGES, rememberVisits } from './pages';

// WCAG 1.4.10 Reflow: at 320 CSS pixels, the width of a phone at 400 % zoom, no page may
// scroll sideways. Tables and charts that need more room scroll inside their own card.
test.describe('on a 320 px phone', () => {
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

  test('the start page of a returning visitor fits a 320 px wide screen', async ({ page }) => {
    await rememberVisits(page);
    await page.goto('/de/');
    await expect(page.getByRole('region', { name: 'Letzte Suchen' })).toBeVisible();
    await expect(page.getByRole('status', { name: /Lädt|Loading/ })).toHaveCount(0);

    const overflow = await page.evaluate(
      () => document.documentElement.scrollWidth - document.documentElement.clientWidth,
    );

    expect(overflow).toBe(0);
  });
});

// On a desktop, every table fits its card; scrolling inside a card is only for small screens.
test.describe('on a laptop', () => {
  test.use({ viewport: { width: 1280, height: 800 } });
  test.skip(({ isMobile }) => isMobile, 'Tables are the desktop layout');

  for (const path of PAGES) {
    test(`${path} shows its tables without scrolling`, async ({ page }) => {
      await page.goto(path);
      await expect(page.getByRole('heading', { level: 1 })).toBeVisible();
      await expect(page.getByRole('status', { name: /Lädt|Loading/ })).toHaveCount(0);

      const clipped = await page.evaluate(() =>
        Array.from(document.querySelectorAll('.table-wrap'))
          .filter((wrap) => wrap.scrollWidth > wrap.clientWidth)
          .map((wrap) => wrap.closest('section')?.querySelector('h2')?.textContent.trim()),
      );

      expect(clipped).toEqual([]);
    });
  }
});
