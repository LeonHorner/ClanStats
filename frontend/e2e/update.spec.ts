import { Page, expect, test } from '@playwright/test';
import { rememberVisits } from './pages';

// The notice of a new version comes from the service worker.
test.use({ serviceWorkers: 'allow' });

async function announceVersion(page: Page): Promise<void> {
  await page.evaluate(async () => {
    await navigator.serviceWorker.ready;
    const version = { hash: 'new' };
    navigator.serviceWorker.dispatchEvent(
      new MessageEvent('message', {
        data: { type: 'VERSION_READY', currentVersion: version, latestVersion: version },
      }),
    );
  });
}

for (const path of ['/de/', '/de/clans/2PQ0LY']) {
  test(`the notice of a new version covers no heading on ${path}`, async ({ page }) => {
    await rememberVisits(page);
    await page.goto(path);
    await page.waitForFunction(() => navigator.serviceWorker.controller !== null);
    const heading = page.getByRole('heading', { level: 1 });
    const before = await heading.boundingBox();

    await announceVersion(page);

    const reload = page.getByRole('button', { name: 'Neu laden' });
    await expect(reload).toBeInViewport({ ratio: 1 });
    expect(await heading.boundingBox()).toEqual(before);
    // Fails when anything lies over the button.
    await reload.click({ trial: true });

    // At the end of the page, the notice stands below the footer and hides none of it.
    await page.evaluate(() => {
      scrollTo(0, document.documentElement.scrollHeight);
    });
    await page.locator('.footer a').last().click({ trial: true });
    await expect(reload).toBeInViewport({ ratio: 1 });
  });
}
