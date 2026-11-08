// Phase 3 golden vectors, produced by running the ORIGINAL TypeScript (instrument.ts, linkify.ts, calculateSmsCount).
// Run from the repo root AFTER gen-golden-phase2.mjs (that one clears the golden folder):
//   node --experimental-strip-types --no-warnings native/tools/golden/gen-golden-phase3.mjs
// Also writes native/app/src/main/java/com/ping/sms/domain/KnownAccountsData.kt, generated from the table in instrument.ts.
import { mkdirSync, writeFileSync, readFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join } from 'node:path';

const OUT = 'native/app/src/test/resources/golden';
const write = (name, obj) => writeFileSync(join(OUT, name), JSON.stringify(obj));
mkdirSync(OUT, { recursive: true });

const { bodies } = await import('./corpus.mjs');
const smsUtils = await import('../../../src/utils/smsUtils.ts');
const linkify = await import('../../../src/utils/linkify.ts');
const instrument = await import('../../../src/utils/instrument.ts');

// ---------- calculateSmsCount ----------
const countTexts = ['', 'a', 'Hello world', 'x'.repeat(159), 'x'.repeat(160), 'x'.repeat(161), 'x'.repeat(306), 'x'.repeat(307), 'x'.repeat(308), 'x'.repeat(459), 'x'.repeat(460),
  'é'.repeat(100), '€'.repeat(80), '{}[]~|\\^'.repeat(10), 'Rs.500 @ ₹?', '\n'.repeat(5), 'a\r\nb', 'ü ö ä ñ à ß Æ æ Ø ø Å å', 'çÇ', 'ç', 'ÿ', 'Ā', 'हिंदी', 'हिंदी'.repeat(20),
  'x'.repeat(69) + 'ā', 'ā'.repeat(70), 'ā'.repeat(71), 'ā'.repeat(134), 'ā'.repeat(135), 'ā'.repeat(136), '😀', '😀'.repeat(35), '😀'.repeat(36), 'ok 👍', '“quoted”', 'it’s', 'a\u00a0b', 'a\tb', '`', '¡¿§¤', '\x1b', 'ΔΦΓΛΩΠΨΣΘΞ', ...bodies];
write('smscount.json', countTexts.map((t) => ({ t, r: smsUtils.calculateSmsCount(t) })));

// ---------- linkify ----------
const linkTexts = [
  '', 'no links here', 'Visit https://example.com now', 'Visit http://example.com/a?b=c#d.', 'see www.example.com, thanks', 'bit.ly/abc123 is short',
  'hdfcbk.io/xyz.', 'Pay at axis.bank.in/pay?id=1)', '(see https://example.com/path_(x))', '(https://example.com)', 'Rs.500.00 debited', 'a.m. and p.m.',
  'mail me at john@example.com please', 'john.doe@mail.example.com', 'Rs.500.00 at example.com.', 'call 1800-123-4567 or visit hdfc.in', 'version 1.2.3 ok',
  'https://t.jio/ISATHI/MWxHL9', 'Android : https://t.jio/ISATHI/MWxHL9 iOS : https://t.jio/ISATHI/ios Dept', 'EXAMPLE.COM/Path', 'HTTPS://EXAMPLE.COM', 'Www.Example.Com',
  'https://1.hdfc.bank.in/HDFCBK/s/abc', 'x.co', 'a.b.c.d.com/x', 'foo.bar', 'foo.com:8080/path', 'foo.com:99999/x', 'https://foo.com:99999/x', 'https://foo', 'https://', 'http://localhost/x',
  'https://user:pw@host.com/x', 'https://host.com\\path', 'https://host.com/a b', 'https://ex ample.com', 'https://exa%mple.com', 'https://[::1]/x', 'https://1.2.3.4/x', 'http://256.1.1.1/x',
  'go to example.com/a, then example.org/b; finally www.third.net!', 'quote "example.com" end', "it's example.com's", '<example.com>', 'a-b.example.com/x-y', '-bad.example.com', 'bad-.example.com',
  'example.comx', 'example.com1', 'example.com-x', 'example.c0m', 'ex_ample.com', 'path/to/file.txt', 'file.txt', 'report.pdf', 'name.in', 'name.in.', 'x.in/y.', 'Rs.1,000.00/- paid',
  'click https://t.co/abc**', 'link: https://a.io/x]', 'link: https://a.io/x}', 'https://a.io/x>', 'https://a.io/x?', 'https://a.io/x!!!', 'http://a.in/b(c)d(e', 'http://a.in/b)',
  'https://münchen.de/x', 'https://例え.jp/x', 'तुरंत example.com/x देखें', 'http://www.', 'www.', 'www.a', 'www.a.b', 'https://www.example.com/', 'hxxps://example.com', 'ftp://example.com',
  'javascript:alert(1)', 'tel:+911234567890', 'file:///etc/passwd', 'example.com\nexample.org', 'a.com b.com\tc.com', 'x.com/\u00a0y',
  ...bodies,
];
const hrefs = ['https://example.com', 'http://example.com:80/x', 'https://www.example.com/a', 'https://WWW.EXAMPLE.COM', 'https://1.hdfc.bank.in/HDFCBK/s/abc', 'https://foo', 'not a url', '', 'https://user@host.com/x', 'https://host.com:abc/x',
  'https://münchen.de/x', 'ftp://a.com', 'https://a.com?x', 'https://a.com#x', 'https://www.a.com:8080', 'https://a..com', 'https://.a.com', 'https://a.com.', 'HTTP://A.COM/B', 'http://ex%61mple.com/x', 'http://ex%zzample.com', 'http://1/x', 'http://0x7f.1/x', 'http://1.2.3/x', 'http://1.2.3.4.5/x', 'http://256.1.1.1/x', 'http://1.2.3.4./x', 'http://999999999999/x', 'ws://a.com', 'wss://www.a.com:1', 'http://a.com:65535', 'http://a.com:65536', 'http://a.com:/x', 'http://:80/x', 'http:///a.com', 'http:\\\\a.com', 'javascript:alert(1)', 'mailto:a@b.com'];
const links = ['example.com', 'http://x.y', 'HTTPS://x.y', 'www.a.b', 'Https://x.y/z'];
write('linkify.json', {
  texts: linkTexts.map((t) => ({ t, parts: linkify.splitLinks(t) })),
  hrefs: hrefs.map((h) => ({ h, web: linkify.isWebUrl(h), host: linkify.hostOf(h) })),
  toHref: links.map((l) => ({ l, r: linkify.toHref(l) })),
});

// ---------- instrument ----------
const extraBodies = [
  'Rs 450.00 spent on Credit Card XX1234 at TESTSHOP', 'INR 99 debited from A/c XX098 on 01-01-26', 'INR 99 debited from A/c XX7098 on 01-01-26', 'Your Debit Card ending 5678 used for Rs 20',
  'Rs 100 paid via Zepto Cash', 'Paid Rs 50 from Amazon Pay Balance', 'Rs.200 spent using Scapia Visa card', 'Rs.200 spent using Scapia Rupay card', 'Rs.200 spent using Scapia card',
  'Card 5151 used for INR 10', 'Credit Card 5151 payment received INR 10', 'UPI debit INR 5.00 from Bank', 'A/c XX7373 credited INR 100', 'A/c XX373 credited INR 20',
  'Acct no. ...4321 debited Rs 10', 'CC ending xx 4455 spent Rs 1', 'Refund of Rs 10 to a/c ending 7001', 'Contribution credited to account XX9999 Rs 10', 'Rs 5 debited via Paytm Wallet',
  'Axis Bank A/c XX7373 debited Rs 500 CreditCard Payment Card XX5151', 'Rs 12 spent on SBI Card ending 2468', 'SBI Card XX2468 spent Rs 12', 'Mobikwik wallet used Rs 3 paid', 'Debit Card XX3579 withdrawn Rs 1000',
  'INR 1 debited A/c no. 123 ', 'INR 1 credited a/c 12345678', 'Rs 3 spent on card **1357', 'Rs 3 spent on credit card **1357', 'freecharge simpl lazypay slice paid Rs 1', 'JIO PAY WALLET paid Rs 2', 'amazon pay used paid Rs 8',
  'Dear Customer, INR 77 credited. Balance INR 1000', 'OTP 123456 for payment of Rs 5', 'balance enquiry Rs 5', 'Hello there', '',
  ...bodies.slice(0, 40),
];
const sendersI = ['AX-AXISBK-S', 'VM-SBICRD', 'JD-HDFCBK-S', 'JAJIOPAY', 'AD-ICICIT-S', 'ZEPTON', 'CP-PTNNPS-S', 'FEDSCP-S', 'AX-FEDBNK-T', 'VK-PAYTM', 'QQ-IDFCFB-S', 'AUBANK', 'AM-YESBNK-S', 'JD-PHONEPE', 'JK-EPFOHO-S', 'XX-ABCDEF', '+919876543210', 'Mom', '', 'ab-cd', 'CPPTNNPS', 'SBIINB', 'ax-sbibnk-s'];
const parseCases = [];
for (const s of sendersI) for (const b of extraBodies) parseCases.push({ s, b, r: instrument.parseInstrument(s, b) });
const keys = parseCases.map((c) => instrument.instrumentKey(c.r));
const labelKeys = [...new Set([...keys, 'sbi:account:1234', 'zepto_cash:wallet:', 'x:account:', 'amazon_pay_balance:wallet:', 'phonepe:credit_card:4444', 'constructorx:card:9', 'icici:debit_card:5', 'a', 'a:b', 'federal:account:1', 'federal:unknown:', 'federal:credit_card:1'])];
const labelCases = labelKeys.map((k) => ({ k, label: instrument.instrumentLabel(k), closed: instrument.isClosedInstrument(k) }));

// message sets for indexInstruments: a mailbox per scenario, ids are synthetic
const mailboxes = [
  [['m1', 'AX-AXISBK-S', 'INR 100 debited A/c XX7373 on 01-01-26'], ['m2', 'AX-AXISBK-S', 'INR 50 debited A/c XX373 on 02-01-26'], ['m3', 'AX-AXISBK-S', 'UPI debit INR 5.00 from account on 03-01-26 debited'], ['m4', 'CP-EPFOHO-S', 'Contribution credited to account XX7373 Rs 10'], ['m5', 'VM-X', 'OTP 123456 debited']],
  [['m1', 'AD-ICICIT-S', 'Rs 5 spent on Card XX5151'], ['m2', 'AD-ICICIT-S', 'Rs 6 spent on Credit Card XX5151'], ['m3', 'AD-ICICIT-S', 'Rs 7 debited A/c XX8888'], ['m4', 'AD-ICICIT-S', 'Rs 8 debited A/c XX9999'], ['m5', 'AD-ICICIT-S', 'Rs 9 debited via UPI']],
  [['m1', 'FEDSCP-S', 'Rs 5 spent on card'], ['m2', 'FEDSCP-S', 'Rs 5 spent Visa'], ['m3', 'AX-FEDBNK-T', 'Rs 9 debited via UPI'], ['m4', 'AX-FEDBNK-T', 'Rs 9 debited A/c XX4321']],
  [['m1', 'JD-PHONEPE', 'Paid Rs 10 using phonepe wallet'], ['m2', 'ZEPTON', 'Rs 100 paid via Zepto Cash'], ['m3', 'AX-AXISBK-S', 'Rs 12 spent SBI Card ending 2468'], ['m4', 'VM-SBICRD', 'Rs 12 spent SBI Card XX2468']],
  extraBodies.map((b, i) => [`x${i}`, sendersI[i % sendersI.length], b]),
];
const indexCases = mailboxes.map((mb) => {
  const sender = new Map(mb.map(([id, s]) => [id, s]));
  const res = instrument.indexInstruments(mb.map(([id, , text]) => ({ id, text })), (id) => sender.get(id) || '');
  return { msgs: mb, result: [...res.entries()] };
});
write('instrument.json', { parse: parseCases, labels: labelCases, index: indexCases });

// ---------- knownAccount (algorithm only, against a SYNTHETIC table swapped into a copy of instrument.ts) ----------
const src = readFileSync('src/utils/instrument.ts', 'utf8');
const startMark = 'const KNOWN_ACCOUNTS: Record<string, KnownAccount> = {';
const a = src.indexOf(startMark);
const b = src.indexOf('\n};', a);
if (a < 0 || b < 0) throw new Error('KNOWN_ACCOUNTS table not found in instrument.ts');
const realBody = src.slice(a + startMark.length, b);
const real = new Function(`return {${realBody}\n}`)();
const synthetic = { 'alpha:account:1111': { name: 'Test A', closed: false }, 'alpha:credit_card:2222': { name: 'Test Card', closed: true }, 'betabk:account:333333': { name: 'Test Beta', closed: false }, 'gamma:wallet:': { name: 'Test Wallet', closed: false }, 'alpha:account:': { name: 'Test Empty', closed: false } };
const patchedDir = join(tmpdir(), `ping-golden-p3-${process.pid}`);
mkdirSync(patchedDir, { recursive: true });
writeFileSync(join(patchedDir, 'phone.ts'), readFileSync('src/utils/phone.ts', 'utf8'));
const synthLit = Object.entries(synthetic).map(([k, v]) => `  ${JSON.stringify(k)}: ${JSON.stringify(v)},`).join('\n');
writeFileSync(join(patchedDir, 'instrument.ts'), src.slice(0, a + startMark.length) + '\n' + synthLit + src.slice(b));
const patched = await import(join(patchedDir, 'instrument.ts'));
const probe = ['alpha:account:1111', 'alpha:account:111', 'alpha:account:11', 'alpha:account:2222', 'alpha:credit_card:2222', 'alpha:credit_card:222', 'calpha:account:1111', 'xalphax:account:1111', 'beta:account:3333', 'betabk:account:3333', 'cpbetabk:account:333333',
  'cpbetabk:account:3333', 'zbetabk:account:99', 'gamma:wallet:', 'gamma:wallet:1', 'alpha:account:', 'alpha:unknown:', 'alpha:account', 'alpha:account:1111:x', '', 'delta:account:1111', 'alpha:card:2222'];
write('known-accounts.json', { table: Object.entries(synthetic).map(([k, v]) => [k, v.name, v.closed]), cases: probe.map((k) => ({ k, r: patched.knownAccount(k) })) });


// ---------- extractOtpCode ----------
const otpTexts = [
  '', 'hello', '123456 is your OTP', 'Your OTP is 482913. Do not share.', 'OTP 1234', 'OTP: 12345678 valid 10 min', 'OTP 123 too short', 'OTP 123456789 too long', 'One time password 556677 for login',
  'Your verification code is 889900', 'Use code 4455 to verify', 'OTP ID 123456 and OTP 654321', 'OTP-ID: 111111 OTP: 222222', 'Ref no 123456 OTP 654321', 'A/c XX1234 OTP 998877', 'a/c 123456 otp 111222',
  'Rs.1500.00 spent, OTP 445566', 'INR 5000 OTP 112233', 'Amount 5000 OTP 112233', 'balance 123456 otp 654321', 'OTP is 351.69 or 112233', 'OTP 12.3456', 'OTP 1234.56 then 654321', 'OTP 1234.5 maybe',
  'x'.repeat(30) + ' OTP 123456', 'XXXX1234 OTP 987654', '**** 1234 OTP 987654', 'card ending 1234 OTP 987654', 'UAN 123456789012 OTP 4455', 'txn 123456 verification 777888', 'Transaction 123456 password 777888',
  'login 1234 pin 5678', 'your PIN 1234', 'G-123456 is your Google verification code', 'g-123456', 'Your code: 12345', 'code 1234 code 123456 code 12345678', '1234 5678 OTP', 'OTP 111111 222222 333333',
  'Dear customer, 123456 is the OTP for txn of Rs 500. OTP valid 5 mins', 'ऑटीपी OTP 135790', 'OTP\n135790', 'OTP:\t135790', 'passcode 2468', 'pass code 2468', 'onetime 2468', 'one-time 2468', 'AUTHORISE 2468', 'authentication 2468',
  'otp ' + '9'.repeat(8), 'otp ' + '9'.repeat(9), 'otp 00000000', 'otp 0123', '₹ 1234 otp 654321', '$1234 otp 654321', 'usd 1234 otp 654321', 'bal: 1234 otp 654321', 'amt.1234 otp 654321',
  ...bodies,
];
write('otp.json', otpTexts.map((t) => ({ t, r: smsUtils.extractOtpCode(t) })));

// ---------- the real table as Kotlin source (generated; the user's own data, copied on request 8 Nov 2026) ----------
const q = (s) => JSON.stringify(s).replace(/\$/g, '\\$');
const rows = Object.entries(real).map(([k, v]) => `        ${q(k)} to KnownAccount(${q(v.name)}, ${v.closed}),`).join('\n');
writeFileSync('native/app/src/main/java/com/ping/sms/domain/KnownAccountsData.kt',
`// GENERATED by native/tools/golden/gen-golden-phase3.mjs from KNOWN_ACCOUNTS in src/utils/instrument.ts. Do not edit by hand.
// Private data (account names and last digits): keep this repository private. The same list lives in Paddhu Pusthakam.
@file:Suppress("ktlint")
package com.ping.sms.domain

object KnownAccountsData {
    val table: List<Pair<String, KnownAccount>> = listOf(
${rows}
    )
}
`);
console.log('otp cases:', otpTexts.length);
console.log('phase 3 golden written:', parseCases.length, 'parse cases,', linkTexts.length, 'link texts,', countTexts.length, 'count texts,', Object.keys(real).length, 'known accounts');
