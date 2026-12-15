// Generates the TypeScript types of the HTTP API from the committed OpenAPI contract.
//   node scripts/api-types.mjs          writes src/app/api/schema.d.ts
//   node scripts/api-types.mjs --check  fails if the committed file is out of date
import { readFile, writeFile } from 'node:fs/promises';
import openapiTS, { astToString } from 'openapi-typescript';

const contract = new URL('../../api/openapi.json', import.meta.url);
const target = new URL('../src/app/api/schema.d.ts', import.meta.url);
const header =
  '// Generated from api/openapi.json by scripts/api-types.mjs. Do not edit: run `npm run api:types`.\n\n';

const generated =
  header + astToString(await openapiTS(JSON.parse(await readFile(contract, 'utf8'))));

if (process.argv.includes('--check')) {
  const committed = await readFile(target, 'utf8').catch(() => '');
  if (committed !== generated) {
    console.error('src/app/api/schema.d.ts is out of date. Run `npm run api:types` and commit it.');
    process.exit(1);
  }
} else {
  await writeFile(target, generated);
}
