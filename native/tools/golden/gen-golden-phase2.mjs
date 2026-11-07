// Phase 2 golden vectors, produced by running the ORIGINAL code: the TypeScript in src/ (imported directly) and the
// Java in android/ (PaddhuShare, PaddhuInbox compiled and run). Run from the repo root:
//   node --experimental-strip-types native/tools/golden/gen-golden-phase2.mjs
// Needs: JDK 17+ (javac), the Android SDK (android.jar) via ANDROID_HOME. Output: native/app/src/test/resources/golden/*.json
// With no argument it runs itself once per (timezone, locale) pair, because the old date code depends on both.
import { spawnSync, execFileSync } from 'node:child_process';
import { mkdirSync, writeFileSync, readFileSync, existsSync, readdirSync, rmSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join } from 'node:path';

const OUT = 'native/app/src/test/resources/golden';
const COMBOS = [
  { tag: 'ist-enin', tz: 'Asia/Kolkata', lang: 'en_IN.UTF-8', locale: 'en-IN' },   // the user's phone (screenshots)
  { tag: 'ny-enus', tz: 'America/New_York', lang: 'en_US.UTF-8', locale: 'en-US' }, // DST + another locale
];

const mode = process.argv[2];
if (!mode) {
  mkdirSync(OUT, { recursive: true });
  for (const f of readdirSync(OUT)) rmSync(join(OUT, f));
  let r = spawnSync(process.execPath, ['--experimental-strip-types', '--no-warnings', process.argv[1], 'static'], { stdio: 'inherit' });
  if (r.status !== 0) process.exit(r.status ?? 1);
  for (const c of COMBOS) {
    r = spawnSync(process.execPath, ['--experimental-strip-types', '--no-warnings', process.argv[1], 'dates', c.tag, c.locale], {
      stdio: 'inherit',
      env: { ...process.env, TZ: c.tz, LANG: c.lang, LC_ALL: c.lang },
    });
    if (r.status !== 0) process.exit(r.status ?? 1);
  }
  process.exit(0);
}

const { senders, bodies, fuzzBodies, threads, contacts, contactQueries, dateQueries } = await import('./corpus.mjs');
const smsUtils = await import('../../../src/utils/smsUtils.ts');
const phone = await import('../../../src/utils/phone.ts');
const dateSearch = await import('../../../src/utils/dateSearch.ts');
// contactSearch.ts has a value-style import of a type (`import { Contact }`) that Node's type stripping cannot drop:
// run an unchanged copy with only that import line made type-only.
const patched = join(tmpdir(), `ping-golden-ts-${process.pid}`);
mkdirSync(patched, { recursive: true });
writeFileSync(join(patched, 'phone.ts'), readFileSync('src/utils/phone.ts', 'utf8'));
writeFileSync(join(patched, 'contactSearch.ts'), readFileSync('src/utils/contactSearch.ts', 'utf8').replace("import { Contact } from '../types.ts';", "import type { Contact } from './types.ts';"));
writeFileSync(join(patched, 'types.ts'), 'export {};');
const contactSearch = await import(join(patched, 'contactSearch.ts'));
const write = (name, obj) => writeFileSync(join(OUT, name), JSON.stringify(obj));

if (mode === 'static') {
  // ---------- Java (original PaddhuShare / PaddhuInbox) ----------
  const sdk = process.env.ANDROID_HOME || process.env.ANDROID_SDK_ROOT;
  const androidJar = [join(sdk || '', 'platforms/android-37.0/android.jar'), ...(sdk && existsSync(join(sdk, 'platforms')) ? readdirSync(join(sdk, 'platforms')).map((p) => join(sdk, 'platforms', p, 'android.jar')) : [])].find(existsSync);
  if (!androidJar) throw new Error('android.jar not found: set ANDROID_HOME');
  const work = join(tmpdir(), `ping-golden-java-${process.pid}`);
  mkdirSync(join(work, 'src/com/ping/sms'), { recursive: true });
  const { copyFileSync } = await import('node:fs');
  for (const f of ['PaddhuShare.java', 'PaddhuInbox.java']) copyFileSync(`android/app/src/main/java/com/ping/sms/${f}`, join(work, 'src/com/ping/sms', f));
  copyFileSync('native/tools/golden/java/GenJava.java', join(work, 'src/com/ping/sms/GenJava.java'));
  execFileSync('javac', ['-cp', androidJar, '-d', join(work, 'out'), ...['PaddhuShare', 'PaddhuInbox', 'GenJava'].map((c) => join(work, `src/com/ping/sms/${c}.java`))], { stdio: 'inherit' });
  const runJava = (lines) => {
    const r = spawnSync('java', ['-cp', `${join(work, 'out')}:${androidJar}`, 'com.ping.sms.GenJava'], { input: lines.join('\n') + '\n', encoding: 'utf8', maxBuffer: 1 << 28 });
    if (r.status !== 0) throw new Error(`java failed: ${r.stderr}`);
    return r.stdout.split('\n').filter((l) => l !== '');
  };
  const b64 = (s) => (s === '' ? '-' : Buffer.from(s, 'utf8').toString('base64'));

  const allBodies = [...bodies, ...fuzzBodies];
  // empty strings encode as an empty base64 token: send a marker the harness can split on
  const javaDet = runJava(allBodies.map((b) => `D ${b64(b)}`)).map((l) => l.split(' ').map(Number));
  const tsTx = allBodies.map((b) => smsUtils.isTransactionSms(b));
  // The TypeScript and the Java copies of the rule are NOT always identical (a finding: see docs/handoff/phase-2.md). The
  // difference is the regex engine: JS `\s` matches a no-break space, the JVM's `\s` does not (Android's engine does).
  // Both answers are recorded; the Kotlin port follows the JS semantics (what the inbox does today) on every engine.
  const disagree = [];
  allBodies.forEach((b, i) => { if (tsTx[i] !== (javaDet[i][0] === 1)) disagree.push(i); });
  if (disagree.length) {
    console.warn(`NOTE: TS and the JVM-run Java isTransactionSms differ on ${disagree.length} of ${allBodies.length} bodies:`);
    for (const i of disagree.slice(0, 20)) console.warn(`  [${i}] ts=${tsTx[i]} java=${javaDet[i][0]} ${JSON.stringify(allBodies[i])}`);
  }
  const stamps = [0, 1, 1730000000000, 1794000000123, 1794000000999, 4102444800000];
  const idLines = [];
  const idKeys = [];
  allBodies.slice(0, 160).forEach((b, i) => stamps.forEach((t) => { idLines.push(`I ${b64(b)} ${t}`); idKeys.push([i, t]); }));
  const ids = runJava(idLines);
  const javaPhone = runJava(senders.map((s) => `P ${b64(s)}`)).map(Number);

  write('detect.json', {
    bodies: allBodies,
    txJava: javaDet.map((x) => x[0]),
    txTs: tsTx.map((x) => (x ? 1 : 0)),
    divergent: disagree,
    fd: javaDet.map((x) => x[1]),
    ids: idKeys.map(([i, t], k) => [i, t, ids[k]]),
    phoneSenders: senders,
    looksLikePhone: javaPhone,
  });

  // ---------- TypeScript ----------
  // categorizeSms: every sender x a curated set of bodies, and every body x a few senders
  const curated = [...bodies.slice(0, 6), ...bodies.slice(60, 70), ...bodies.slice(95, 100), ...bodies.slice(-12), ''];
  const cases = [];
  senders.forEach((s, si) => curated.forEach((b) => [false, true].forEach((c) => cases.push([si, bodies.indexOf(b) >= 0 ? bodies.indexOf(b) : -1, c, smsUtils.categorizeSms(s, b, c)]))));
  const mainSenders = ['+919876543210', 'AX-AXISBK-S', 'AX-AXISBK-T', 'VM-SHOPPE-P', 'HDFCBK', 'AB-CD-E', 'AX-PHONPE'];
  bodies.forEach((b, bi) => mainSenders.forEach((s) => cases.push([senders.indexOf(s) >= 0 ? senders.indexOf(s) : -2, bi, false, smsUtils.categorizeSms(s, b, false)])));
  // The sender index -2 means "not in the senders list": carry the sender text for those rows explicitly instead
  const cat = [];
  const catSenders = [...senders];
  const sidx = (s) => { let i = catSenders.indexOf(s); if (i < 0) { catSenders.push(s); i = catSenders.length - 1; } return i; };
  senders.forEach((s) => curated.forEach((b) => [false, true].forEach((c) => cat.push([sidx(s), allBodiesIndex(b), c, smsUtils.categorizeSms(s, b, c)]))));
  bodies.forEach((b, bi) => mainSenders.forEach((s) => cat.push([sidx(s), bi, false, smsUtils.categorizeSms(s, b, false)])));
  fuzzBodies.forEach((b, fi) => ['AX-AXISBK-S', 'HDFCBK'].forEach((s) => cat.push([sidx(s), bodies.length + fi, false, smsUtils.categorizeSms(s, b, false)])));
  function allBodiesIndex(b) { const i = allBodies.indexOf(b); if (i < 0) throw new Error('curated body not in corpus'); return i; }
  write('categorize.json', { senders: catSenders, bodies: allBodies, cases: cat });

  write('threads.json', threads.map((t) => ({ address: t.address, last: t.last, bodies: t.bodies, isContact: t.isContact, result: smsUtils.categorizeThread(t.address, t.last, t.bodies, t.isContact) })));

  // phone helpers
  const strings = [...new Set([...senders, ...contacts.map((c) => c.phoneNumber), ...contacts.map((c) => c.name), '+91-98765-43210', '0091 98765 43210', '12345678901234567', '+', '()', '+()-', '1 2 3 4 5 6 7', '٣٤٥٦٧٨٩', 'ǅ', 'İstanbul', 'Straße', 'ﬃ', 'Å', 'e\u0301', 'ÀÉÎ', 'ǈ', '\u0130', 'ΑΣ'])];
  write('phone.json', strings.map((s) => ({ s, digits: phone.phoneDigits(s), key: phone.phoneKey(s), isPhone: phone.isPhoneNumber(s), norm: phone.normalizeText(s), biz: phone.businessKey(s) })));

  // date search parsing
  write('datesearch-parse.json', dateQueries.map((q) => ({ q, r: dateSearch.parseSearchQuery(q) })));
  write('datesearch-describe.json', [
    {}, { year: 2025 }, { month: 6 }, { month: 6, year: 2026 }, { day: 22, month: 10 }, { day: 22, month: 10, year: 2026 }, { day: 1 }, { day: 5, year: 2024 }, { month: 12, day: 31 },
  ].map((c) => ({ c, d: dateSearch.describeDate(c) })));

  // contacts (collation: JS localeCompare uses the default locale; the sort order is part of the golden)
  write('contacts.json', {
    contacts,
    dedupe: contactSearch.dedupeContacts(contacts).map((c) => c.id),
    queries: contactQueries.map((q) => ({ q, ids: contactSearch.searchContacts(contacts, q).map((c) => c.id) })),
  });
  console.log('static golden written:', allBodies.length, 'bodies,', cat.length, 'categorize cases,', threads.length, 'threads');
} else if (mode === 'dates') {
  const [, , , tag, locale] = process.argv;
  const RealDate = Date;
  let fixed = null;
  globalThis.Date = class extends RealDate {
    constructor(...a) { if (a.length === 0 && fixed !== null) super(fixed); else super(...a); }
    static now() { return fixed ?? RealDate.now(); }
  };
  const resolved = Intl.DateTimeFormat().resolvedOptions();
  if (!resolved.locale.toLowerCase().startsWith(locale.toLowerCase().slice(0, 2)) || !resolved.timeZone) throw new Error(`env not applied: ${JSON.stringify(resolved)}`);
  const H = 3600e3, D = 24 * H;
  const nows = ['2026-11-07T07:00:00Z', '2026-03-09T12:00:00Z', '2026-11-02T12:00:00Z', '2026-01-01T00:30:00Z', '2026-12-31T23:30:00Z', '2026-06-15T18:29:59Z'].map((s) => RealDate.parse(s));
  const offsets = [0, 1000, 59e3, 60e3, 5 * H, 11 * H, 12 * H, 13 * H, 24 * H - 1, 24 * H, 25 * H, 47 * H, 48 * H, 6 * D, 6 * D + 23 * H, 7 * D - 1, 7 * D, 8 * D, 30 * D, 100 * D, 200 * D, 365 * D, 400 * D, 800 * D, 2000 * D, -1000, -H, -5 * H, -D, -3 * D, -40 * D];
  const rows = [];
  for (const now of nows) {
    fixed = now;
    const stamps = new Set(offsets.map((o) => now - o));
    // local-calendar edges around "now": midnight today / yesterday / 7 days ago, new year, DST changes
    const n = new RealDate(now);
    for (const [y, m, d, hh, mm] of [
      [n.getFullYear(), n.getMonth(), n.getDate(), 0, 0], [n.getFullYear(), n.getMonth(), n.getDate(), 23, 59], [n.getFullYear(), n.getMonth(), n.getDate() - 1, 0, 0],
      [n.getFullYear(), n.getMonth(), n.getDate() - 1, 23, 59], [n.getFullYear(), n.getMonth(), n.getDate() - 6, 12, 0], [n.getFullYear(), n.getMonth(), n.getDate() - 7, 0, 0],
      [n.getFullYear(), 0, 1, 0, 0], [n.getFullYear() - 1, 11, 31, 23, 59], [2026, 2, 8, 1, 59], [2026, 2, 8, 3, 0], [2026, 2, 7, 12, 0], [2026, 10, 1, 0, 30], [2026, 10, 1, 1, 30], [2026, 10, 1, 3, 0],
      [2024, 1, 29, 12, 0], [2020, 11, 31, 23, 59], [1999, 11, 31, 23, 59], [2026, 11, 7, 12, 10], [2026, 11, 7, 0, 5], [2026, 11, 7, 12, 0], [2026, 11, 7, 0, 0], [2026, 11, 7, 23, 59],
    ]) stamps.add(new RealDate(y, m, d, hh, mm).getTime());
    stamps.add(0);
    for (const t of [...stamps].sort((a, b) => a - b)) {
      rows.push({ now, t, conv: smsUtils.formatConversationTime(t), detail: smsUtils.formatMessageDetailTime(t), full: smsUtils.formatFullDateTime(t) });
    }
  }
  fixed = null;
  const crit = [{}, { year: 2026 }, { month: 11 }, { day: 7 }, { year: 2026, month: 11 }, { year: 2026, month: 11, day: 7 }, { month: 3, day: 8 }, { month: 11, day: 1 }, { year: 2025 }, { year: 1999, month: 12, day: 31 }, { day: 31 }, { month: 12 }, { month: 1, day: 1 }, { year: 2024, month: 2, day: 29 }];
  const matchTs = [...new Set(rows.map((r) => r.t))].slice(0, 400);
  write(`dates-${tag}.json`, {
    tag, tz: resolved.timeZone, locale: resolved.locale,
    rows,
    matches: crit.map((c) => ({ c, ts: matchTs.filter((t) => dateSearch.matchesDate(t, c)) })),
    matchTs,
  });
  console.log(`dates ${tag}: ${rows.length} rows, tz ${resolved.timeZone}, locale ${resolved.locale}`);
}
