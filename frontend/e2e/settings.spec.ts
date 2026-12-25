import { expect, test } from '@playwright/test';

test('theme and language have the same space between label and choice', async ({
  page,
}, testInfo) => {
  await page.goto('/de/');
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

test.describe('in the dark design', () => {
  test.use({ colorScheme: 'dark' });

  test('the selected options draw their edge inside the switch option', async ({
    page,
  }, testInfo) => {
    await page.goto('/de/');
    if (testInfo.project.name === 'phone') {
      await page.getByRole('button', { name: 'Einstellungen' }).click();
    }
    const selected = page.locator(
      '.settings .segmented-option:has(input:checked):visible, .settings .segmented-option[aria-current]:visible',
    );
    await expect(selected).toHaveCount(2);

    // Anything drawn outside the option, or a light line at its top, makes the space above and
    // below it look different.
    const shadows = await selected.evaluateAll((all) =>
      all.map((option) => getComputedStyle(option).boxShadow),
    );

    const edge = 'rgb(10, 15, 27) 0px -3px 0px 0px inset';
    expect(shadows).toEqual([edge, edge]);
  });
});
