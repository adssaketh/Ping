#!/usr/bin/env node
/**
 * Scores scripts/spam-hard.csv (INVENTED tricky scams and tricky legitimate texts: Hindi, Telugu, Hinglish, disguised words,
 * scams copying bank / OTP / delivery wording) with the app's real decision (model weights + the CURRENT rules and safe patterns from
 * scripts/spam-rules.mjs + the registered-sender rule), per sensitivity, and lists every mistake with its cause.
 * Usage: node scripts/spam-hard-eval.mjs [--model=/tmp/model-full.json] [--set=scripts/spam-hard-2.csv] [--rules=old-rules.mjs] [--quiet]
 */
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { compileModel, scoreMessage, isSpamResult, SPAM_THRESHOLDS } from './spam/score.js';

const here = path.dirname(fileURLToPath(import.meta.url));
const args = Object.fromEntries(process.argv.slice(2).map((a) => { const [k, v] = a.replace(/^--/, '').split('='); return [k, v === undefined ? true : v]; }));
const { RULES, SAFE } = await import(path.resolve(args.rules || path.join(here, 'spam-rules.mjs')));
const raw = JSON.parse(fs.readFileSync(path.resolve(args.model || path.join(here, '../native/app/src/main/assets/spam-model.json')), 'utf8'));
const model = compileModel({ ...raw, rules: RULES, safe: SAFE });

const text = fs.readFileSync(path.resolve(args.set || path.join(here, 'spam-hard.csv')), 'utf8');
const rows = []; { // tiny CSV reader (quoted fields)
  let r = [], f = '', q = false;
  for (let i = 0; i < text.length; i++) { const c = text[i];
    if (q) { if (c === '"') { if (text[i + 1] === '"') { f += '"'; i++; } else q = false; } else f += c; }
    else if (c === '"') q = true; else if (c === ',') { r.push(f); f = ''; }
    else if (c === '\n' || c === '\r') { if (c === '\r' && text[i + 1] === '\n') i++; r.push(f); f = ''; if (r.some((x) => x.trim())) rows.push(r); r = []; }
    else f += c; }
  if (f || r.length) { r.push(f); rows.push(r); }
}
const data = rows.slice(1).map(([label, kind, sender, t]) => ({ spam: label === 'spam', kind, sender, t }));

let summary = {};
for (const [level, thr] of Object.entries(SPAM_THRESHOLDS)) {
  let tp = 0, fp = 0, tn = 0, fn = 0; const byKind = {}; const misses = [];
  for (const d of data) {
    const r = scoreMessage(model, d.t);
    const pred = isSpamResult(r, d.sender, thr);
    const k = (byKind[d.kind] ||= { ok: 0, n: 0 }); k.n++; if (pred === d.spam) k.ok++;
    if (pred && d.spam) tp++; else if (pred && !d.spam) fp++; else if (!pred && !d.spam) tn++; else fn++;
    if (pred !== d.spam) misses.push({ ...d, why: d.spam ? (r.safe ? 'safe-shortcut' : /^[a-z]{2}-/i.test(d.sender) && !r.strong ? 'registered-sender' : `low score ${r.p.toFixed(2)}`) : `flagged p=${r.p.toFixed(2)}${r.strong ? ' strong' : ''}` });
  }
  summary[level] = { spamCaught: `${tp}/${tp + fn}`, falseAlarms: `${fp}/${fp + tn}`, mistakes: misses.length };
  if (level === 'balanced' && !args.quiet) {
    console.log('--- per kind at Balanced (correct/total) ---');
    for (const [k, v] of Object.entries(byKind)) console.log(`${k.padEnd(20)} ${v.ok}/${v.n}`);
    console.log('--- mistakes at Balanced ---');
    for (const m of misses) console.log(`${m.spam ? 'MISSED SPAM' : 'FALSE ALARM'} [${m.kind}] (${m.why}) ${m.sender}: ${m.t.slice(0, 80)}`);
  }
}
console.log('--- summary ---'); console.table(summary);
