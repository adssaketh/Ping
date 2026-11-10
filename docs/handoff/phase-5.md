# Phase 5 handoff: spam protection (10 Nov 2026)

## Done
- `domain/SpamScorer`: tokenizer, scorer, Relaxed/Balanced/Strict decision, sender key and on-device learning, ported line by line from `src/spam/*.js` and `classifier.ts`. **Golden-tested** against the old JavaScript (`gen-golden-phase5.mjs`, 237 invented texts, 3 sensitivities x 24 senders, 3 learning sequences incl. the 2000-word cap): 8 tests, 0 failures. The model file used for the vectors is copied next to them (`golden/spam-model.json`).
- `domain/SpamRules`: which conversations are spam (blocked sender -> spam; cleared sender, someone you wrote to, a contact -> never; else the newest incoming text is scored) and the brand-new-text rule used for quiet notifications.
- `data/spam/SpamEngine` (+ `SpamModelSource`): loads the model once off the main thread (a downloaded file wins over the built-in `assets/spam-model.json` when it parses), feeds `InboxStore.spamIds`, receive path (`SpamCheck`), Not spam / Report spam (sender verdict + learning from the newest 3 incoming texts), Reset.
- Wired: inbox Spam folder, profile-menu count, unread badges, chat spam banner, chat menu and long-press sheet rows, details chips, link-sheet warning, quiet notifications.
- Tests: `SpamGoldenTest` (sharedTest: also runs on the emulator job), `SpamEngineTest` (10, Room). Dev and prod: 344 tests each, 0 failures.
- CI: `native-build.yml` regenerates the Phase 5 vectors (before the diff check) and trains the model for the APK AFTER the check (`continue-on-error`; falls back to the committed `assets/spam-model.json`).

## Not done
- **Model updates from GitHub Releases (A7)**: DECIDED 10 Nov 2026: **no model updates, by the user's choice**. The model ships inside each build (CI trains it from the junioralive data when the APK is built; the committed model is the fallback). Nothing is downloaded, nothing to host. (Original note: not built.) The repo is meant to be private; Releases cannot be downloaded without a login. Needs the user's decision (ship the model in each build, or host only the model file in a small public repo).
- **Sender-reputation signal**: researched, nothing built (see below).
- Renders of the spam banner; emulator run of the spam golden tests on Android's regex engine.

## Sender-reputation research (report only, wait for approval)
Searched twice. Found: India's DLT registry is run by the operators and TRAI; the only public lookup is TRAI's header portal (`smsheader.trai.gov.in`), which asks for an OTP login and is meant for people, not apps. The DoT has blacklisted fraud headers in batches (press release), but no public list or API turned up. **No public, no-login lookup API exists as far as I found**; I found no licence or rate-limit terms for anything usable. Not found is not proof of absence. Recommendation: build nothing now.

## Behaviour notes
- The old WebView code scored any text containing the word "constructor" as NaN (Object.prototype lookup), so it was never spam in-app. The old Java path and this port ignore it (unknown word).
- Notification path vs in-app: the old Java notification check ignored "you replied" and used the phone's contacts; now one rule serves both.
- Learned words past 2000: ties keep the order Room returns (by word); the old app kept insertion order. Rare.
- The committed `public/spam-model.json` is trained on the 87 seed rows only; CI trains the real one for the APK.

## Unknown / device only
Quiet spam notifications, Spam folder on real messages, scoring time on a large inbox (scores are cached until the learned words change), how the CI-trained model behaves vs today's.

## Next chat must verify
CI on the Phase 5 commit (both jobs, and "Native messaging test" which has never run), the repo is private, and the user's decision on model updates.

## Addendum: can the model be made better? (measured, 10 Nov 2026)
Script: `scripts/spam-experiment.mjs` (not part of the build). 5-fold cross-validation on junioralive (2,053 unique rows, 736 spam) + the 87 seed rows, text model only:

| Model | AUC | recall at 1% false positives |
|---|---|---|
| A. current (naive Bayes on words) | 0.9994 | 0.993 |
| B. logistic regression, words | 0.9945 | 0.980 |
| C. + word pairs | 0.9936 | 0.982 |
| D. + character 3-5-grams | 0.9918 | 0.970 |

- **The current model is not the weak part on this data.** The three alternatives do not beat it.
- **The 87.1% held-out recall of the trainer is caused by the "safe" shortcut, not the model.** All 11 of the 85 held-out spam texts that got through matched a SAFE pattern (credited / order / OTP wording); the classifier itself missed 0. Several are marketing texts the dataset labels "spam" but the app deliberately keeps in Promotions, so the metric disagrees with the app's own policy.
- **This dataset cannot show real-world gains:** it is made of repeated templates (near-perfect scores for every model). What matters in practice is new scam wording, Hindi / Telugu / Hinglish, and obfuscation ("K Y C", "Cl1ck"); nothing here measures that.
- Not measured: robustness to obfuscated or non-English scams, and any dataset beyond junioralive.
- Candidate datasets found, **none approved, licences unverified**: Shade63/scam-classification-multiclass (14,000 Indian-context rows; licence "same as original"), gandharvbakshi SMS dataset (73,470 rows, MIT, gated, labels partly model-predicted), Mendeley Mishra and Soni (5,971 rows; licence not seen), OpenTextShield (MIT, 180M-parameter BERT: too heavy for the phone).
- Decided by the user: online = **downloads only** (model files in, no SMS text out).

## Addendum 2: dataset licences checked (10 Nov 2026)
Read from the pages themselves:
- **junioralive/india-spam-sms-classification** (in use): `LICENSE` is MIT, Copyright (c) 2024 JuniorAlive. Cleared; the README accepts contributions through a form.
- **Mendeley "SMS Phishing Dataset" (Mishra and Soni, 5,971 rows)**: CC BY 4.0 (attribution required), downloadable without login, file hash verified. **Cleared, but not useful**: mostly English chat messages and Western smishing (only 90 of 5,971 rows use Indian-style wording). Tested as extra training data (`--extra`): naive Bayes false positives on the Indian held-out folds went from 16 to 44 (precision 0.979 -> 0.943), AUC 0.9994 -> 0.9991. **Not used.**
- **Shade63/scam-classification-multiclass** (14,000 rows): licence says "Same as original dataset", the original is not named, no licence tag. **Not cleared.**
- **gandharvbakshi SMS datasets**: card says MIT, but also offers commercial licensing on request, says the messages come from real-world sources (possible personal data), the labels are partly LLM-predicted, and downloads need a Hugging Face login. **Not used.**
- **OpenTextShield**: MIT, but a 180M-parameter model and no public training data. **Not used.**
- UCI SMS Spam Collection: licence not verified here. Not used (English, not Indian).
Result: no cleared dataset improves the model on Indian messages. The most useful next data is the user's own Report spam / Not spam taps (already learned on the phone) and new junioralive contributions.

## Addendum 3: harder test sets and new rules (10 Nov 2026)
- `scripts/spam-hard.csv` (72 rows) and `scripts/spam-hard-2.csv` (53 rows): INVENTED messages (Hindi, Telugu, Hinglish, disguised words, scams copying bank / OTP / delivery wording, and tricky legitimate texts), each with a sender kind. `scripts/spam-hard-eval.mjs` scores them with the app's real decision (model + rules + safe shortcut + registered-sender rule): `node scripts/spam-hard-eval.mjs --model=<model.json> [--set=scripts/spam-hard-2.csv] [--rules=old-rules.mjs]`.
- Baseline (old rules, Balanced): set 1 caught 23/40 scams, 3/32 false alarms. The misses: 9 scams copying bank / OTP / delivery wording passed the "safe" shortcut; 8 Hindi / Telugu scams scored low.
- Rules rewritten around "scam hooks" (`scripts/spam-rules.mjs`): a strong rule also switches off the safe and registered-sender shortcuts. New hooks: link on a disposable domain (.xyz .top .tk ...), "share / read the code with our agent", code plus prize / refund, "not you? call <mobile number>" (toll-free 1800 does not match), pay a fee to release / unfreeze, share card / OTP on a mobile number, "reply with this OTP"; Hindi and Telugu patterns for KYC, blocked account / SIM, lottery, electricity cut, job, arrest. Tightened: "KYC updated successfully" no longer matches, "lucky draw" alone is not strong, police needs arrest / warrant / registered case, "card blocked as per your request" is not a scam.
- Result: set 1 (tuned on): 39/40 caught, 2/32 false alarms. Set 2 (written AFTERWARDS, different wording): old rules 18/27 and 6/26; new rules before the last five fixes 23/27 and 6/26; after the last fixes 27/27 and 4/26 (**those five fixes came from set 2's own failures, so set 2 is no longer a clean test**; a third fresh set is needed for an honest number).
- Real dataset (held-out check) unchanged: accuracy 0.951, precision 0.974, recall 0.871, 2 false positives.
- Not fixed: unknown personal numbers that mention "lucky draw", "lottery", "KYC" or "telegram" in chat still reach the Spam folder (the model's word weights are over-confident; 2 on set 1, 4 on set 2). They are never deleted, and contacts and people you replied to are exempt. `--shrink=` on the trainer was tried (0.45, 0.3, 0.2): changes of 1 message at 0.45 (noise), fewer scams caught below that; default kept at 0.6.
- `public/spam-model.json` is now the FULL model (junioralive + seed: 1539 words, MIT data), copied to `native/app/src/main/assets/`. Golden vectors regenerated with 362 texts incl. both hard sets: SpamGoldenTest (8) and SpamEngineTest (10) pass.
- Uploaded `combined_dataset.csv` (10,961 rows, no source or licence; UK SMS spam, Enron emails, pharmacy spam emails, invented lines; 34 rows Indian-style): added to training it raised false positives 16 -> 255 (precision 0.979 -> 0.742). **Not used.**
- Old app: `src/spam/*` is untouched; the old app (main branch) keeps the OLD rules until it is rebuilt. Only the native app uses the new ones.

## Addendum 4: third test set, scored ONCE, no tuning afterwards (10 Nov 2026)
`scripts/spam-hard-3.csv`: 60 invented messages (29 scam, 31 legitimate), new scam types the rules had never seen (APK-install, UPI-PIN / collect request, fake e-challan, FASTag, credit-limit, stock-tip group, registration-fee jobs, gas subsidy, ITR refund, wrong-number tipster) plus lookalike legitimate texts (bank, IPO, SIP, insurance, school, personal). Same full model, only the rules differ. Balanced:

| Rules | Scams caught | False alarms |
|---|---|---|
| old | 20/29 | 1/31 |
| new | 20/29 | 0/31 |

So on a set neither written for nor tuned against, **the new rules catch the same number of scams as the old ones** (one fewer false alarm: not meaningful). The earlier gains (23 -> 39 on set 1, 18 -> 27 on set 2) were largely fitting to those sets. Strict: 26/29 with 4/31 false alarms for both.
Missed at Balanced (9): APK-install links in Hindi and Telugu, "enter your UPI PIN to receive money" (English and Hindi), a Telugu investment scam, a Telugu gas-subsidy scam, a wrong-number tipster ("tips to make Rs 5,000 daily"), an OTP "tell this code to the delivery agent", a registered-sender YONO "update PAN" link.
Rule ideas that follow from the misses (NOT applied, applying them makes set 3 a tuned set; a set 4 would be needed): a link ending in `.apk` is a scam hook; "enter your UPI PIN to receive" is a scam hook (no one needs a PIN to receive money); Telugu investment and subsidy wording.

## Addendum 5: private account names removed from the code (10 Nov 2026)
Decision by the user: the repo stays public until the whole app is built, then it goes private; the account table must not be in public code, and CI gets it later from a secret.
- `domain/KnownAccountsData.kt` is now an empty-by-default table with a loader (`install(json)`); `AppGraph.instruments` installs it from the git-ignored asset `assets/known-accounts.json` (missing or damaged file = empty table, chips show the plain parsed text). No account name or digit is left in committed code (checked: no "Saketh" outside handoff notes).
- `gen-golden-phase3.mjs` no longer writes the real table; the golden vectors only ever used an invented table (unchanged). `native-build.yml` no longer diff-checks `KnownAccountsData.kt`.
- `native/tools/private/export-known-accounts.mjs`: LOCAL ONLY exporter (42 accounts read from the old `instrument.ts`). `docs/private-accounts.md` has the CI steps for after the repo is private (secret `PING_KNOWN_ACCOUNTS_BASE64` + one workflow step): to do together.
- Consequence until then: the APK from CI has no account names on chips (it shows e.g. "Axis ••1234" from the message); a build compiled with the export step does.
- NOT done: history. The old table is still in git history of `native-rewrite` (Phase 3a to 5) and in `src/utils/instrument.ts` on `main`; both public. Rewriting history and forks/caches are outside what this change can fix.

## Addendum 6: model updates decision (10 Nov 2026)
The user chose **no model updates** (A7's download is dropped, like the Indus Appstore work). Consequences: no hosting, no network code for the spam model, `INTERNET` is not needed for spam. `AndroidSpamModelSource` still checks for a file named `spam-model-downloaded.json` in the app's private folder before using the built-in model; nothing ever writes it, so it is dead code. It can be deleted in a later clean-up (low risk: delete the branch in `load()` and `SpamEngine.useModel`).
