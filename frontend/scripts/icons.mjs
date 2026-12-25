// Writes the application icons (manifest, favicon, Apple touch icon) and the logo of the
// navigation from the paintings in `brand/` with Playwright's Chromium. Run after changing one of
// them or `public/favicon.svg`: `npm run icons`.
import { chromium } from '@playwright/test';
import { readFileSync, writeFileSync } from 'node:fs';

const dataUrl = (type, path) => `data:${type};base64,${readFileSync(path).toString('base64')}`;
const painting = (name) => dataUrl('image/webp', `brand/${name}.webp`);
const ICON = painting('icon');
// Keeps the banner inside the safe zone, the inner 80 % circle.
const MASKABLE = painting('maskable');
// Only the banner, for small sizes: by day for the light and by night for the dark theme.
const CLOSE_UP = painting('close-up');
const CLOSE_UP_NIGHT = painting('close-up-night');
// Browser tabs are too small for the painting and get a simplified banner.
const FAVICON = dataUrl('image/svg+xml', 'public/favicon.svg');

const browser = await chromium.launch();
const page = await browser.newPage();

/** The image as a square file of `size` pixels. */
async function resized(source, size, type = 'image/png') {
  const url = await page.evaluate(
    async ([source, size, type]) => {
      const image = new Image(size, size);
      image.src = source;
      await image.decode();
      const canvas = document.createElement('canvas');
      canvas.width = canvas.height = size;
      const context = canvas.getContext('2d');
      context.imageSmoothingQuality = 'high';
      context.drawImage(image, 0, 0, size, size);
      return canvas.toDataURL(type, 0.9);
    },
    [source, size, type],
  );
  return Buffer.from(url.slice(url.indexOf(',') + 1), 'base64');
}

const icons = {
  'public/icons/icon-192.png': await resized(ICON, 192),
  'public/icons/icon-512.png': await resized(ICON, 512),
  'public/icons/maskable-192.png': await resized(MASKABLE, 192),
  'public/icons/maskable-512.png': await resized(MASKABLE, 512),
  'public/icons/apple-touch-icon.png': await resized(ICON, 180),
  'src/app/ui/brand-mark-day.webp': await resized(CLOSE_UP, 108, 'image/webp'),
  'src/app/ui/brand-mark-night.webp': await resized(CLOSE_UP_NIGHT, 108, 'image/webp'),
};
for (const [name, data] of Object.entries(icons)) {
  writeFileSync(name, data);
}

// favicon.ico with PNG images of 32 and 48 pixels.
const images = [await resized(FAVICON, 32), await resized(FAVICON, 48)];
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
