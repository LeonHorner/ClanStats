// Draws the application icons (manifest, favicon, Apple touch icon) from the ClanStats shield of
// src/app/ui/brand-mark.ts with Playwright's Chromium. Run after changing the shield:
// `node scripts/icons.mjs`.
import { chromium } from '@playwright/test';
import { writeFileSync } from 'node:fs';

const NAVY = '#0f1626';
const SHIELD = '#3f73cc';
const STAR = '#f2b53a';
const EDGE = '#f2f4f8';

/** The shield in a square of `size`, scaled to `share` of the side, on an optional background. */
function svg(size, share, background) {
  const scale = (size * share) / 58;
  const x = (size - 52 * scale) / 2;
  const y = (size - 58 * scale) / 2;
  const back = background ? `<rect width="${size}" height="${size}" fill="${background}"/>` : '';
  return `<svg xmlns="http://www.w3.org/2000/svg" width="${size}" height="${size}" viewBox="0 0 ${size} ${size}">${back}
<g transform="translate(${x} ${y}) scale(${scale})" stroke="${EDGE}" stroke-linejoin="round">
<path d="M26 3l21 7v17c0 14-9 23-21 28C14 50 5 41 5 27V10z" fill="${SHIELD}" stroke-width="2.5"/>
<path d="M26 14l4 8 9 1-6.5 6 1.7 9L26 34l-8.2 4 1.7-9L13 23l9-1z" fill="${STAR}" stroke-width="2"/>
</g></svg>`;
}

const browser = await chromium.launch();
const page = await browser.newPage();
async function png(size, share, background) {
  await page.setViewportSize({ width: size, height: size });
  await page.setContent(
    `<style>*{margin:0}body{background:transparent}</style>${svg(size, share, background)}`,
  );
  return page.locator('svg').screenshot({ omitBackground: true });
}

const icons = {
  'icons/icon-192.png': await png(192, 0.9),
  'icons/icon-512.png': await png(512, 0.9),
  // Maskable icons keep the shield inside the safe zone, the inner 80 % circle.
  'icons/maskable-192.png': await png(192, 0.6, NAVY),
  'icons/maskable-512.png': await png(512, 0.6, NAVY),
  'icons/apple-touch-icon.png': await png(180, 0.7, NAVY),
};
for (const [name, data] of Object.entries(icons)) {
  writeFileSync('public/' + name, data);
}
writeFileSync('public/favicon.svg', svg(64, 0.95));

// favicon.ico with PNG images of 32 and 48 pixels.
const images = [await png(32, 0.95), await png(48, 0.95)];
const header = Buffer.alloc(6 + 16 * images.length);
header.writeUInt16LE(0, 0);
header.writeUInt16LE(1, 2);
header.writeUInt16LE(images.length, 4);
let offset = header.length;
images.forEach((image, index) => {
  const size = [32, 48][index];
  const entry = 6 + 16 * index;
  header.writeUInt8(size, entry);
  header.writeUInt8(size, entry + 1);
  header.writeUInt16LE(1, entry + 4);
  header.writeUInt16LE(32, entry + 6);
  header.writeUInt32LE(image.length, entry + 8);
  header.writeUInt32LE(offset, entry + 12);
  offset += image.length;
});
writeFileSync('public/favicon.ico', Buffer.concat([header, ...images]));
await browser.close();
