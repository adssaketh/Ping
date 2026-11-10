#!/usr/bin/env node
/**
 * Experiment (not part of the build): which kind of on-device model separates spam from legitimate Indian SMS best?
 * 5-fold cross-validation on junioralive + the seed file (de-duplicated, seed always in training), comparing
 *   A. the current trainer (Bernoulli naive Bayes on word presence)
 *   B. logistic regression on words
 *   C. logistic regression on words + word pairs
 *   D. logistic regression on words + word pairs + character 3-5-grams
 * Text model only (the scam rules and the "safe" shortcut are the same for all and left out).
 * Usage: node scripts/spam-experiment.mjs [--csv=file.csv] [--extra=more-training-rows.csv]  (extra rows are added to TRAINING only; tests stay on the main dataset)
 */
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const here = path.dirname(fileURLToPath(import.meta.url));
const DATASET_URL = 'https://raw.githubusercontent.com/junioralive/india-spam-sms-classification/main/dataset/spam_ham_india.csv';
const args = Object.fromEntries(process.argv.slice(2).map((a) => { const [k, v] = a.replace(/^--/, '').split('='); return [k, v === undefined ? true : v]; }));

function parseCsv(text) {
  const rows = []; let row = []; let field = ''; let quoted = false;
  for (let i = 0; i < text.length; i++) {
    const c = text[i];
    if (quoted) { if (c === '"') { if (text[i + 1] === '"') { field += '"'; i++; } else quoted = false; } else field += c; }
    else if (c === '"') quoted = true;
    else if (c === ',') { row.push(field); field = ''; }
    else if (c === '\n' || c === '\r') { if (c === '\r' && text[i + 1] === '\n') i++; row.push(field); field = ''; if (row.some((x) => x.trim() !== '')) rows.push(row); row = []; }
    else field += c;
  }
  row.push(field); if (row.some((x) => x.trim() !== '')) rows.push(row);
  return rows;
}
function readLabelled(csvText) {
  const rows = parseCsv(csvText.replace(/^\uFEFF/, ''));
  const header = rows[0].map((h) => h.trim().toLowerCase());
  let m = header.findIndex((h) => ['msg', 'message', 'text', 'sms', 'v2'].includes(h));
  let l = header.findIndex((h) => ['label', 'class', 'category', 'v1'].includes(h));
  if (m < 0 || l < 0) { m = 0; l = 1; }
  const out = [];
  for (const r of rows.slice(1)) {
    const label = String(r[l] || '').trim().toLowerCase(); const text = String(r[m] || '').trim();
    if (!text || (label !== 'spam' && label !== 'ham')) continue;
    out.push({ text, spam: label === 'spam' });
  }
  return out;
}

const URL_RE = /(?:https?:\/\/|www\.)\S+|\b[a-z0-9-]{2,}\.(?:com|in|co|ly|link|xyz|top|info|me|net|org|app|cc|tk|page|site|online)\b(?:\/\S*)?/g;
const MONEY_RE = /(?:rs\.?|inr|\u20B9)\s*\d[\d,]*(?:\.\d+)?/g;
const PHONE_RE = /\b(?:\+?91[\s-]?)?[6-9]\d{9}\b/g;
const WORD_RE = /[\p{L}\p{M}_]{2,}/gu;
const norm = (t) => String(t || '').toLowerCase().replace(URL_RE, ' __url__ ').replace(MONEY_RE, ' __money__ ').replace(PHONE_RE, ' __phone__ ').replace(/\d+/g, ' __num__ ');
const orderedWords = (t) => norm(t).match(WORD_RE) || [];

function featuresOf(text, mode) {
  const words = orderedWords(text);
  const f = new Set(words);
  if (mode >= 2) for (let i = 0; i + 1 < words.length; i++) f.add(words[i] + ' ' + words[i + 1]);
  if (mode >= 3) {
    for (const w of new Set(words)) {
      if (w.startsWith('__')) continue;
      const p = `<${w}>`;
      for (let n = 3; n <= 5; n++) for (let i = 0; i + n <= p.length; i++) f.add('#' + p.slice(i, i + n));
    }
  }
  return [...f];
}

// ---- A: current trainer ----
function trainNB(train) {
  const df = new Map(); let nS = 0, nH = 0;
  for (const r of train) { r.spam ? nS++ : nH++; for (const t of new Set(orderedWords(r.text))) { const e = df.get(t) || [0, 0]; e[r.spam ? 0 : 1]++; df.set(t, e); } }
  const w = new Map();
  for (const [t, [s, h]] of df) { if (s + h < 3) continue; let x = Math.log((s + 1) / (nS + 2)) - Math.log((h + 1) / (nH + 2)); w.set(t, Math.max(-3, Math.min(3, x)) * 0.6); }
  return (text) => { let lo = Math.log(0.25 / 0.75); for (const t of new Set(orderedWords(text))) lo += w.get(t) || 0; return lo; };
}

// ---- B/C/D: logistic regression, Adagrad, L2 ----
function trainLR(train, mode, { epochs = 12, lr = 0.4, l2 = 1e-5, minDf = 2 } = {}) {
  const docs = train.map((r) => ({ f: featuresOf(r.text, mode), y: r.spam ? 1 : 0 }));
  const df = new Map(); for (const d of docs) for (const f of d.f) df.set(f, (df.get(f) || 0) + 1);
  const ids = new Map(); for (const [f, c] of df) if (c >= minDf) ids.set(f, ids.size);
  const X = docs.map((d) => ({ f: d.f.map((x) => ids.get(x)).filter((x) => x !== undefined), y: d.y }));
  const w = new Float64Array(ids.size); const g = new Float64Array(ids.size).fill(1e-8); let b = Math.log(0.25 / 0.75);
  const pos = X.filter((d) => d.y).length; const wPos = Math.min(3, (X.length - pos) / Math.max(1, pos)); // mild class weight
  let seed = 7; const rnd = () => (seed = (Math.imul(seed, 1664525) + 1013904223) >>> 0) / 4294967296;
  const order = X.map((_, i) => i);
  for (let e = 0; e < epochs; e++) {
    for (let i = order.length - 1; i > 0; i--) { const j = Math.floor(rnd() * (i + 1)); [order[i], order[j]] = [order[j], order[i]]; }
    for (const i of order) {
      const d = X[i]; let z = b; for (const k of d.f) z += w[k];
      const p = 1 / (1 + Math.exp(-Math.max(-30, Math.min(30, z))));
      const err = (p - d.y) * (d.y ? wPos : 1);
      for (const k of d.f) { const gr = err + l2 * w[k]; g[k] += gr * gr; w[k] -= (lr * gr) / Math.sqrt(g[k]); }
    }
  }
  return (text) => { let z = b; for (const f of featuresOf(text, mode)) { const k = ids.get(f); if (k !== undefined) z += w[k]; } return z; };
}

function metrics(scored) {
  // scored: [{s, y}] ; AUC, recall at FPR<=1% and <=2%, and at the fixed 0.85 cut of the app (logit 1.735)
  const pos = scored.filter((x) => x.y), neg = scored.filter((x) => !x.y);
  const sorted = [...scored].sort((a, b) => b.s - a.s);
  let auc = 0; { let rank = 0; const asc = [...scored].sort((a, b) => a.s - b.s); asc.forEach((x, i) => { if (x.y) rank += i + 1; }); auc = (rank - (pos.length * (pos.length + 1)) / 2) / (pos.length * neg.length); }
  const recallAt = (fpr) => { const maxFp = Math.floor(neg.length * fpr); let fp = 0, tp = 0; for (const x of sorted) { if (x.y) tp++; else { fp++; if (fp > maxFp) break; } } return tp / pos.length; };
  const cut = Math.log(0.85 / 0.15); let tp = 0, fp = 0; for (const x of scored) if (x.s >= cut) x.y ? tp++ : fp++;
  return { auc, r1: recallAt(0.01), r2: recallAt(0.02), recall85: tp / pos.length, fp85: fp, prec85: tp / Math.max(1, tp + fp) };
}

const seed = readLabelled(fs.readFileSync(path.join(here, 'spam-seed.csv'), 'utf8'));
const dataset = readLabelled(args.csv ? fs.readFileSync(path.resolve(args.csv), 'utf8') : await (await fetch(DATASET_URL)).text());
const seen = new Set(); const rows = [];
for (const r of dataset) { const k = r.text.toLowerCase().replace(/\s+/g, ' '); if (!seen.has(k)) { seen.add(k); rows.push(r); } }
let s0 = 11; const rnd0 = () => (s0 = (Math.imul(s0, 1664525) + 1013904223) >>> 0) / 4294967296;
for (let i = rows.length - 1; i > 0; i--) { const j = Math.floor(rnd0() * (i + 1)); [rows[i], rows[j]] = [rows[j], rows[i]]; }
const extra = args.extra ? readLabelled(fs.readFileSync(path.resolve(args.extra), 'utf8')) : [];
const K = 5; const results = { A: [], B: [], C: [], D: [], ...(extra.length ? { 'A+extra': [], 'B+extra': [] } : {}) };
for (let k = 0; k < K; k++) {
  const test = rows.filter((_, i) => i % K === k); const train = rows.filter((_, i) => i % K !== k);
  for (const r of seed) for (let i = 0; i < 3; i++) train.push(r);
  const withExtra = [...train, ...extra];
  const models = { A: trainNB(train), B: trainLR(train, 1), C: trainLR(train, 2), D: trainLR(train, 3), ...(extra.length ? { 'A+extra': trainNB(withExtra), 'B+extra': trainLR(withExtra, 1) } : {}) };
  for (const [name, f] of Object.entries(models)) for (const r of test) results[name].push({ s: f(r.text), y: r.spam });
  process.stderr.write(`fold ${k + 1}/${K} done\n`);
}
console.log(`rows: ${rows.length} (${rows.filter((r) => r.spam).length} spam), seed ${seed.length}; ${K}-fold CV, pooled`);
const label = { 'A+extra': 'A + extra data (--extra)', 'B+extra': 'B + extra data (--extra)', A: 'A naive Bayes (current)', B: 'B LR words', C: 'C LR words+pairs', D: 'D LR words+pairs+char n-grams' };
for (const [name, sc] of Object.entries(results)) {
  const m = metrics(sc);
  console.log(`${label[name].padEnd(34)} AUC ${m.auc.toFixed(4)} | recall@1%FP ${m.r1.toFixed(3)} | recall@2%FP ${m.r2.toFixed(3)} | at app cut 0.85: recall ${m.recall85.toFixed(3)} precision ${m.prec85.toFixed(3)} FP ${m.fp85}`);
}
