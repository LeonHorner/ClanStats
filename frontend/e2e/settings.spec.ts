import { expect, test } from '@playwright/test';
import { openSettings, rememberVisits } from './pages';

test('all settings have the same space between label and choice', async ({ page }) => {
  await page.goto('/de/');
  const panel = await openSettings(page);

  const spaces = await panel.locator('.settings-legend').evaluateAll((all) =>
    all.map((label) => {
      const choice = label.nextElementSibling?.getBoundingClientRect();
      return Math.round((choice?.top ?? 0) - label.getBoundingClientRect().bottom);
    }),
  );

  expect(spaces).toEqual([8, 8, 8]);
});

for (const path of ['/de/', '/de/clans/2PQ0LY']) {
  test(`the settings open over ${path} without moving it`, async ({ page }) => {
    await page.goto(path);
    const heading = page.getByRole('heading', { level: 1 });
    const before = await heading.boundingBox();

    const panel = await openSettings(page);
    // Only the start page has a picture to choose.
    await expect(panel.getByRole('group', { name: 'Titelbild' })).toHaveCount(
      path === '/de/' ? 1 : 0,
    );

    expect(await heading.boundingBox()).toEqual(before);
    const box = await panel.boundingBox();
    const size = page.viewportSize();
    expect(box?.y).toBeGreaterThanOrEqual(0);
    expect((box?.y ?? 0) + (box?.height ?? 0)).toBeLessThanOrEqual(size?.height ?? 0);

    // Playwright clicks only what nothing else covers.
    await panel.getByRole('radio', { name: 'Dunkel' }).click();
    await expect(page.locator('html')).toHaveAttribute('data-theme', 'dark');

    await panel.getByRole('button', { name: 'Einstellungen schließen' }).click();
    await expect(panel).toBeHidden();
  });
}

test('the scene follows the clock until the visitor lets it follow the design', async ({
  page,
}) => {
  const picture = () =>
    page
      .locator('.content')
      .evaluate((content) => getComputedStyle(content, '::before').backgroundImage);
  await page.clock.setFixedTime(new Date(2026, 0, 15, 20));
  await page.emulateMedia({ colorScheme: 'light' });
  await page.goto('/de/');
  await expect.poll(picture).toContain('night');

  const panel = await openSettings(page);
  await panel.getByRole('radio', { name: 'Wie Design' }).click();
  await expect.poll(picture).toContain('day');
  await page.reload();
  await expect.poll(picture).toContain('day');
  await page.emulateMedia({ colorScheme: 'dark' });
  await expect.poll(picture).toContain('night');
});

test('the top bar takes over name and settings when the start page scrolls', async ({ page }) => {
  await page.setViewportSize({ width: page.viewportSize()?.width ?? 0, height: 420 });
  await page.goto('/de/');
  const name = page.getByRole('banner').getByRole('link', { name: 'ClanStats' });
  await expect(page.getByRole('heading', { level: 1 })).toBeInViewport();
  await expect(name).toBeHidden();

  await page.getByRole('contentinfo').scrollIntoViewIfNeeded();
  await expect(name).toBeInViewport();
  await openSettings(page);
  await page.keyboard.press('Escape');

  await name.click();
  await expect(page.getByRole('heading', { level: 1 })).toBeInViewport();
  await expect(name).toBeHidden();
});

test.describe('in the dark design', () => {
  test.use({ colorScheme: 'dark' });

  test('the selected options sit evenly in their switch', async ({ page }) => {
    await page.goto('/de/');
    await openSettings(page);
    const selected = page.locator(
      '.settings .segmented-option:has(input:checked):visible, .settings .segmented-option[aria-current]:visible',
    );
    await expect(selected).toHaveCount(2);

    const layouts = await selected.evaluateAll((all) =>
      all.map((option) => {
        const box = option.getBoundingClientRect();
        const track = option.closest('.segmented')?.getBoundingClientRect();
        return {
          above: Math.round(box.top - (track?.top ?? 0)),
          below: Math.round((track?.bottom ?? 0) - box.bottom),
          // An edge on one side only would move the visible middle away from the text.
          shadow: getComputedStyle(option).boxShadow,
        };
      }),
    );

    const even = { above: 4, below: 4, shadow: 'none' };
    expect(layouts).toEqual([even, even]);
  });
});

for (const [theme, name] of [
  ['Hell', 'day'],
  ['Dunkel', 'night'],
] as const) {
  // The system design is the opposite, so that the visitor's choice has to win.
  test.describe(`with the design "${theme}" picked`, () => {
    test.use({ colorScheme: name === 'day' ? 'dark' : 'light' });

    test(`the logo shows the banner by ${name}`, async ({ page }) => {
      await page.goto('/de/clans/2PQ0LY');
      await openSettings(page);
      const logo = page.locator('app-brand-mark:visible');
      await expect(logo).toHaveCount(1);

      await page.getByRole('radio', { name: theme }).click();

      await expect(logo).toHaveCSS('background-image', new RegExp(`brand-mark-${name}`));
    });
  });
}

test('the status bar of the phone has the color of the sky, and of the page below', async ({
  page,
}) => {
  await page.clock.setFixedTime(new Date(2026, 0, 15, 22));
  await rememberVisits(page);
  await page.goto('/de/');
  const color = page.locator('meta[name="theme-color"]').first();
  const night = '#0c1427';
  await expect(color).toHaveAttribute('content', night);
  await expect(page.locator('body')).toHaveCSS('background-color', 'rgb(12, 20, 39)');

  await page.evaluate(() => {
    scrollTo(0, 500);
  });

  await expect(color).not.toHaveAttribute('content', night);
  await expect(page.locator('body')).toHaveCSS('background-color', 'rgb(245, 246, 248)');
});
