import { expect, test } from '@playwright/test';
import { rememberVisits } from './pages';

test('theme and language have the same space between label and choice', async ({
  page,
}, testInfo) => {
  await page.goto('/de/clans/2PQ0LY');
  if (testInfo.project.name === 'phone') {
    await page.getByRole('button', { name: 'Einstellungen' }).click();
  }
  const labels = page.locator('.settings-legend:visible');
  const choices = page.locator('.settings .segmented:visible');
  await expect(labels).toHaveCount(2);
  await expect(choices).toHaveCount(2);

  const bottoms = await labels.evaluateAll((all) =>
    all.map((label) => label.getBoundingClientRect().bottom),
  );
  const tops = await choices.evaluateAll((all) =>
    all.map((choice) => choice.getBoundingClientRect().top),
  );

  expect(tops.map((top, index) => Math.round(top - bottoms[index]))).toEqual([8, 8]);
});

for (const visitor of ['first', 'returning'] as const) {
  test(`the scene of the start page leaves the settings free for a ${visitor} visitor`, async ({
    page,
  }) => {
    if (visitor === 'returning') {
      await rememberVisits(page);
    }
    await page.goto('/de/');
    await page.getByRole('button', { name: 'Einstellungen' }).click();

    // Playwright clicks only what nothing else covers.
    await page.getByRole('radio', { name: 'Dunkel' }).click();
    await expect(page.locator('html')).toHaveAttribute('data-theme', 'dark');

    const panel = await page.locator('#settings-panel').boundingBox();
    const name = await page.getByRole('heading', { level: 1 }).boundingBox();
    expect(name?.y).toBeGreaterThanOrEqual((panel?.y ?? 0) + (panel?.height ?? 0));
  });
}

test.describe('in the dark design', () => {
  test.use({ colorScheme: 'dark' });

  test('the selected options sit evenly in their switch', async ({ page }, testInfo) => {
    await page.goto('/de/clans/2PQ0LY');
    if (testInfo.project.name === 'phone') {
      await page.getByRole('button', { name: 'Einstellungen' }).click();
    }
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

    test(`the logo shows the banner by ${name}`, async ({ page }, testInfo) => {
      await page.goto('/de/clans/2PQ0LY');
      if (testInfo.project.name === 'phone') {
        await page.getByRole('button', { name: 'Einstellungen' }).click();
      }
      const logo = page.locator('app-brand-mark:visible');
      await expect(logo).toHaveCount(1);

      await page.getByRole('radio', { name: theme }).click();

      await expect(logo).toHaveCSS('background-image', new RegExp(`brand-mark-${name}`));
    });
  });
}
