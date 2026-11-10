// Phase 5 golden vectors, produced by running the ORIGINAL JavaScript (src/spam/tokenize.js, score.js, classifier.ts).
// Run from the repo root AFTER gen-golden-phase3.mjs (phase 2 clears the golden folder):
//   node --experimental-strip-types --no-warnings native/tools/golden/gen-golden-phase5.mjs
// The model used is public/spam-model.json; a copy is written next to the vectors so the Kotlin tests score with the SAME file.
import { mkdirSync, writeFileSync, readFileSync, copyFileSync } from 'node:fs';
import { join } from 'node:path';

const OUT = 'native/app/src/test/resources/golden';
const write = (name, obj) => writeFileSync(join(OUT, name), JSON.stringify(obj));
mkdirSync(OUT, { recursive: true });

const { bodies, senders } = await import('./corpus.mjs');
const { tokenize } = await import('../../../src/spam/tokenize.js');
const score = await import('../../../src/spam/score.js');
const classifier = await import('../../../src/spam/classifier.ts');

copyFileSync('public/spam-model.json', join(OUT, 'spam-model.json'));
const raw = JSON.parse(readFileSync('public/spam-model.json', 'utf8'));
const model = score.compileModel(raw);

// SYNTHETIC texts (invented): every scam rule, every "safe" pattern, links, money, phone numbers, other scripts.
const extra = [
  '', ' ', 'Hello', 'ok', 'Your OTP is 482913. Do not share it with anyone.', 'Dear customer your KYC will expire today. Update now at http://kyc-update.xyz/a',
  'KYC pending. Click here to verify your account', 'Your account will be blocked today, verify now', 'Your SIM has been suspended. Call 9876543210',
  "Congratulations! You've won a lucky draw prize of Rs. 25,00,000", 'You have been selected as the winner. Claim now', 'lottery jackpot winner',
  'Your electricity bill is overdue and power will be disconnected tonight. Call 9123456780', 'Your power connection will be cut today unless you pay',
  'CBI officer: a case is filed, digital arrest warrant issued', 'Police case against your number: pay to avoid arrest', 'customs officer parcel arrest warrant',
  'Click here to claim your reward http://bit.ly/x1', 'tap below link to view offer', 'visit http://abc.top for details', 'open http://abc.tk now',
  'Pre-approved personal loan of Rs 5,00,000 instantly, no documents', 'instant loan approved, no CIBIL check', 'loan offer for you',
  'Work from home part time job earn Rs 5000 daily, join our Telegram', 'WhatsApp us on 9000000000 to start', 'earn 2000 per day from home',
  'Your parcel is held, pay customs fee of Rs 49', 'courier delivery charges pending, pay now', 'delivery fee required to release package',
  'Cashback of Rs 200 is yours, claim now before it expires', 'gift voucher redeem today', 'claim your reward',
  'Win big at the casino, deposit bonus 100%', 'Rummy bonus: join now and win', 'Fantasy cricket win cash, join now',
  'Reply STOP to opt-out. T&C apply', 'unsubscribe from our list', 'terms apply, tc apply',
  'Rs.500.00 debited from A/c no. XX1234 on 01-01-26 UPI Ref 123456789012', 'INR 1,250.50 credited to your account', 'Avl Bal Rs 10,000',
  'Your order ORD12345 is out for delivery. Track: https://shop.example.in/t/abc', 'Your order has been shipped, AWB 1234567890', 'delivered today',
  'Appointment confirmed for tomorrow 10am', 'Booking confirmed. PNR 1234567890', 'boarding pass attached',
  "Payment of Rs 100 received. You've paid Rs 50 to a store", 'You have paid Rs 20', 'Withdrawal of Rs 2000 done', 'payment successful',
  'Verification code 123456', 'Your login code is 8 4 7 2', 'security code: 7788', 'passcode 4455', 'one time password 112233',
  'KYC expire now: your OTP is 112233', 'win lottery: debited Rs 100', 'Your order is ready. Congratulations, you won a gift!',
  'Free entry to win a prize. Call now 9876543210 or visit www.winprize.in', 'Hi, are you free tonight?', 'Mom, I will be late today', 'happy birthday!!',
  'call +91 98765 43210 or 98765-43210', 'call 09876543210', 'ring +919876543210 now', 'amount rs.1,000.50 and inr 500 and \u20B9750',
  'visit example.com/offer now', 'see www.example.org and shop.example.co', 'HTTP://LOUD.EXAMPLE.COM/PATH', 'a.b', 'file.txt report.pdf',
  'KYC', 'kyc update', 'upi blocked', 'A/C will be BLOCKED today', 'card has been suspended', 'number is being disconnected',
  'You\u2019ve won a prize', 'you\u2019ve been selected', 'Congratulation lucky winner',
  '\u0939\u093F\u0902\u0926\u0940 \u0938\u0902\u0926\u0947\u0936 \u0906\u092A\u0915\u093E \u0916\u093E\u0924\u093E', '\u0C24\u0C46\u0C32\u0C41\u0C17\u0C41 \u0C38\u0C02\u0C26\u0C47\u0C36\u0C02 \u0C2E\u0C40 \u0C16\u0C3E\u0C24\u0C3E',
  'caf\u00E9 \u00FCber stra\u00DFe', 'ONLY CAPS WORDS HERE NOW', 'MiXeD CaSe KyC ExPiRe', '\u0130STANBUL \u0130\u0130', 'emoji \uD83D\uDE00 time \uD83D\uDC4D', 'a b c d', '__url__ __num__ __money__',
  '123 456 789', '1234567890', '98765 43210', 'x'.repeat(500), 'click here '.repeat(30),
  ...bodies,
];
// the invented hard sets (Hindi, Telugu, Hinglish, disguised words, lookalikes): the Hindi / Telugu rules must match the same way in Kotlin
const hardTexts = [];
for (const file of ['scripts/spam-hard.csv', 'scripts/spam-hard-2.csv']) {
  const csv = readFileSync(file, 'utf8');
  let r = [], f = '', q = false, first = true;
  const flush = () => { if (r.length) { if (!first && r[3]) hardTexts.push(r[3]); first = false; } r = []; };
  for (let i = 0; i < csv.length; i++) { const c = csv[i];
    if (q) { if (c === '"') { if (csv[i + 1] === '"') { f += '"'; i++; } else q = false; } else f += c; }
    else if (c === '"') q = true; else if (c === ',') { r.push(f); f = ''; }
    else if (c === '\n' || c === '\r') { if (c === '\r' && csv[i + 1] === '\n') i++; r.push(f); f = ''; flush(); }
    else f += c; }
  if (f) r.push(f); flush();
}
const texts = Array.from(new Set([...extra, ...hardTexts]));

// ---------- tokenize ----------
write('spam-tokenize.json', texts.map((t) => ({ t, tokens: tokenize(t) })));

// ---------- score (no learned words, and with a learned map) ----------
const learnedSample = { kyc: 1.5, offer: -1.2, hello: 0.9, claim: -2, congratulations: 0.4, mom: -1.8, __url__: 1 };
write('spam-score.json', texts.map((t) => {
  const a = score.scoreMessage(model, t);
  const b = score.scoreMessage(model, t, learnedSample);
  return { t, a: { p: a.p, lo: a.logOdds, safe: a.safe, strong: a.strong }, b: { p: b.p, lo: b.logOdds, safe: b.safe, strong: b.strong } };
}));
write('spam-learned-sample.json', learnedSample);

// ---------- final decision: text x sender x sensitivity (through classifier.ts) ----------
const decisionSenders = ['AX-EPFOHO-S', 'JD-AXISBK', 'VM-SBICRD', '+919876543210', '9876543210', 'Mom', '', 'ab-cd', 'ABCDEFGHIJK', 'xx-abcdefghijk-t', ' AX-AXISBK-S ', 'AXISBK', ...senders.slice(0, 12)];
const levels = ['relaxed', 'balanced', 'strict'];
write('spam-decision.json', {
  senders: decisionSenders,
  levels,
  thresholds: classifier.SPAM_THRESHOLDS,
  cases: texts.map((t) => {
    const s = score.scoreMessage(model, t);
    return { t, d: decisionSenders.map((sender) => levels.map((lv) => classifier.isSpamScore({ p: s.p, safe: s.safe, strong: s.strong }, sender, lv))) };
  }),
});

// ---------- sender keys ----------
const keyInputs = ['', ' ', '+91 94942 02618', '9494202618', '094942 02618', '12345', '1234567', '123456', 'AX-AXISBK-S', 'Mom', ' ab-CD ', '+1 (555) 010-9999', '919494202618', 'x1y2z3a4b5c6d7', '\u0939\u093F\u0902', 'ABC123', '12-34-567'];
write('spam-senderkey.json', keyInputs.map((s) => ({ s, k: classifier.senderKey(s) })));

// ---------- learning: sequences of taps (each step's resulting map is checked) ----------
const tapPairs = [
  ['Win a lottery prize now, claim your reward at http://a.xyz', true],
  ['Your electricity bill power will be cut tonight call 9123456780', true],
  ['Hello Mom, dinner is ready', false],
  ['Congratulations winner lucky draw selected', true],
  ['Congratulations winner lucky draw selected', false],
  ['Your order ORD99 is out for delivery', false],
  ['Click here for a pre-approved loan offer', true],
  ['__num__ __url__ __money__', true],
  ['a b c', true],
  ['', false],
  ['Free recharge offer: tap the link below', true],
  ['\u0939\u093F\u0902\u0926\u0940 \u0938\u0902\u0926\u0947\u0936 \u0906\u092A\u0915\u093E \u0916\u093E\u0924\u093E', true],
  ['KYC update needed today kyc kyc kyc', true],
  ['KYC update needed today kyc kyc kyc', true],
  ['KYC update needed today kyc kyc kyc', true],
  ['KYC update needed today kyc kyc kyc', true],
  ['KYC update needed today kyc kyc kyc', false],
];
const seqs = [];
{
  let learned = {};
  const steps = [];
  for (const [t, spam] of tapPairs) {
    learned = score.learnStep(model, learned, t, spam);
    steps.push({ t, spam, learned: { ...learned }, keys: Object.keys(learned) });
  }
  seqs.push({ start: {}, steps });
}
{
  // a second run that starts from a non-empty map
  let learned = { ...learnedSample };
  const steps = [];
  for (const [t, spam] of tapPairs.slice(0, 8)) {
    learned = score.learnStep(model, learned, t, spam);
    steps.push({ t, spam, learned: { ...learned }, keys: Object.keys(learned) });
  }
  seqs.push({ start: { ...learnedSample }, steps });
}
{
  // more than LEARN_CAP (2000) learned words: the strongest 2000 are kept
  const start = {};
  for (let i = 0; i < 2005; i++) {
    const word = 'w' + String.fromCharCode(97 + (i % 26)) + String.fromCharCode(97 + (Math.floor(i / 26) % 26)) + String.fromCharCode(97 + (Math.floor(i / 676) % 26)) + 'zz';
    start[word] = Math.round((((i * 37) % 400) - 200)) / 100; // -2.00 .. 1.99, many ties
  }
  const t = 'Win a lottery prize now claim reward offer';
  const learned = score.learnStep(model, start, t, true);
  seqs.push({ start, steps: [{ t, spam: true, learned, keys: Object.keys(learned) }] });
}
write('spam-learn.json', seqs);

// ---------- model facts the Kotlin loader must reproduce ----------
write('spam-model-facts.json', {
  version: raw.version, bias: raw.bias, weightCount: Object.keys(raw.weights).length, rules: raw.rules.length, safe: raw.safe.length,
  thresholds: score.SPAM_THRESHOLDS,
});
console.log('spam golden written:', texts.length, 'texts');
