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
