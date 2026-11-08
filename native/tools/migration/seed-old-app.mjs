// Seeds the OLD Ping (debug build) with the synthetic fixture, through the WebView's DevTools port, for the emulator
// migration test (.github/workflows/native-migration.yml). Usage: node seed-old-app.mjs <fixture.json> <package>
// Needs: adb on PATH, the old app installed and started once, Node 22 (global WebSocket).
import { readFileSync } from 'node:fs';
import { execFileSync } from 'node:child_process';
const [fixturePath, pkg = 'com.ping.sms'] = process.argv.slice(2);
const fx = JSON.parse(readFileSync(fixturePath, 'utf8'));
const adb = (...a) => execFileSync('adb', a, { encoding: 'utf8' }).trim();

const pid = adb('shell', 'pidof', pkg).split(/\s+/)[0];
if (!pid) throw new Error(`${pkg} is not running`);
adb('forward', 'tcp:9222', `localabstract:webview_devtools_remote_${pid}`);
let pages;
for (let i = 0; i < 30 && !pages?.length; i++) {
  try { pages = await (await fetch('http://127.0.0.1:9222/json')).json(); } catch { /* not up yet */ }
  if (!pages?.length) await new Promise((r) => setTimeout(r, 1000));
}
const page = pages?.find((p) => p.url.startsWith('https://localhost')) ?? pages?.[0];
if (!page) throw new Error('no WebView page found: is WebView debugging enabled in this build?');
const ws = new WebSocket(page.webSocketDebuggerUrl);
await new Promise((res, rej) => { ws.onopen = res; ws.onerror = rej; });
let id = 0;
const call = (method, params) => new Promise((res, rej) => {
  const mine = ++id;
  const onMsg = (ev) => { const m = JSON.parse(ev.data); if (m.id === mine) { ws.removeEventListener('message', onMsg); m.error ? rej(new Error(JSON.stringify(m.error))) : res(m.result); } };
  ws.addEventListener('message', onMsg);
  ws.send(JSON.stringify({ id: mine, method, params }));
});
// The old app writes its in-memory state back to localStorage whenever it is hidden (visibilitychange / pagehide, see
// useDebouncedPersist in SMSContext.tsx). Its state is empty, so that would overwrite what we seed. Write-protect the seeded keys
// inside the page: from now on only this script (flag __seeding) may change them.
const keys = Object.keys(fx.local);
await call('Runtime.evaluate', { expression: `(function(){ var orig = Storage.prototype.setItem; var locked = ${JSON.stringify(keys)}; window.__seeding = false;
  Storage.prototype.setItem = function(k, v){ if (!window.__seeding && locked.indexOf(k) >= 0) return; return orig.call(this, k, v); }; window.__origSetItem = orig; })()` });
for (const [k, v] of Object.entries(fx.local)) {
  const r = await call('Runtime.evaluate', { expression: `window.__seeding = true; localStorage.setItem(${JSON.stringify(k)}, ${JSON.stringify(v)}); window.__seeding = false; localStorage.getItem(${JSON.stringify(k)}).length`, returnByValue: true });
  if (r.result?.value !== v.length) throw new Error(`seeding ${k} failed: ${JSON.stringify(r)}`);
}
ws.close();
// Chromium commits localStorage to disk a few seconds AFTER setItem, so a quick force-stop loses it. Wait, send the app to the
// background (a flush point), wait again, stop it, and then prove the data is really in the WebView's files.
await new Promise((r) => setTimeout(r, 8000));
adb('shell', 'input', 'keyevent', 'KEYCODE_HOME');
await new Promise((r) => setTimeout(r, 4000));
adb('shell', 'am', 'force-stop', pkg);
await new Promise((r) => setTimeout(r, 1000));
// look for a value only the SEEDED data contains (the old app's own empty state has the key name but not this id)
const onDisk = adb('shell', `run-as ${pkg} sh -c 'grep -rl conv-dev-7 app_webview 2>/dev/null | head -3'`);
if (!onDisk) throw new Error('the seeded conversations are NOT on disk (never flushed, or overwritten by the old app): the migration test would be meaningless');
console.log('localStorage found on disk in:', onDisk.replace(/\s+/g, ' '));
// SharedPreferences (written while the app is stopped)
const xml = (name, entries) => {
  const body = Object.entries(entries).map(([k, v]) =>
    Array.isArray(v) ? `<set name="${k}">${v.map((s) => `<string>${s.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/"/g, '&quot;')}</string>`).join('')}</set>`
    : typeof v === 'boolean' ? `<boolean name="${k}" value="${v}" />`
    : typeof v === 'number' ? `<long name="${k}" value="${v}" />`
    : `<string name="${k}">${String(v).replace(/&/g, '&amp;').replace(/</g, '&lt;')}</string>`).join('');
  return `<?xml version='1.0' encoding='utf-8' standalone='yes' ?><map>${body}</map>`;
};
for (const [name, entries] of Object.entries(fx.prefs)) {
  // ONE string for the device shell: `adb shell a b c` is re-split there, which broke `sh -c 'mkdir -p ... && cat > ...'`
  execFileSync('adb', ['shell', `run-as ${pkg} sh -c 'mkdir -p shared_prefs && cat > shared_prefs/${name}.xml'`], { input: xml(name, entries) });
}
console.log('old app seeded:', Object.keys(fx.local).length, 'localStorage keys,', Object.keys(fx.prefs).length, 'preference files');
