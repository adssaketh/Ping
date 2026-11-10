#!/usr/bin/env node
/**
 * LOCAL ONLY. Writes the user's private account table (names and last digits) from the old app's `KNOWN_ACCOUNTS` in
 * src/utils/instrument.ts to a JSON file the native app reads at start-up (`assets/known-accounts.json`, ignored by git).
 *   node native/tools/private/export-known-accounts.mjs [out-file]
 * Default out-file: native/app/src/main/assets/known-accounts.json
 * Do NOT run this in a public CI job and never commit the output: the CI build gets the file from a secret (docs/private-accounts.md).
 */
import { readFileSync, writeFileSync, mkdirSync } from 'node:fs';
import { dirname } from 'node:path';

const out = process.argv[2] || 'native/app/src/main/assets/known-accounts.json';
const src = readFileSync('src/utils/instrument.ts', 'utf8');
const startMark = 'const KNOWN_ACCOUNTS: Record<string, KnownAccount> = {';
const a = src.indexOf(startMark);
const b = src.indexOf('\n};', a);
if (a < 0 || b < 0) throw new Error('KNOWN_ACCOUNTS table not found in src/utils/instrument.ts');
const table = new Function(`return {${src.slice(a + startMark.length, b)}\n}`)();
const rows = Object.entries(table).map(([key, v]) => ({ key, name: v.name, closed: !!v.closed }));
mkdirSync(dirname(out), { recursive: true });
writeFileSync(out, JSON.stringify(rows, null, 1));
console.log(`wrote ${rows.length} accounts to ${out} (private: do not commit)`);
