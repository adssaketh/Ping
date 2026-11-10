# Phase 5 handoff: spam protection (10 Nov 2026)

## Done
- `domain/SpamScorer`: tokenizer, scorer, Relaxed/Balanced/Strict decision, sender key and on-device learning, ported line by line from `src/spam/*.js` and `classifier.ts`. **Golden-tested** against the old JavaScript (`gen-golden-phase5.mjs`, 237 invented texts, 3 sensitivities x 24 senders, 3 learning sequences incl. the 2000-word cap): 8 tests, 0 failures. The model file used for the vectors is copied next to them (`golden/spam-model.json`).
- `domain/SpamRules`: which conversations are spam (blocked sender -> spam; cleared sender, someone you wrote to, a contact -> never; else the newest incoming text is scored) and the brand-new-text rule used for quiet notifications.
- `data/spam/SpamEngine` (+ `SpamModelSource`): loads the model once off the main thread (a downloaded file wins over the built-in `assets/spam-model.json` when it parses), feeds `InboxStore.spamIds`, receive path (`SpamCheck`), Not spam / Report spam (sender verdict + learning from the newest 3 incoming texts), Reset.
- Wired: inbox Spam folder, profile-menu count, unread badges, chat spam banner, chat menu and long-press sheet rows, details chips, link-sheet warning, quiet notifications.
- Tests: `SpamGoldenTest` (sharedTest: also runs on the emulator job), `SpamEngineTest` (10, Room). Dev and prod: 344 tests each, 0 failures.
- CI: `native-build.yml` regenerates the Phase 5 vectors (before the diff check) and trains the model for the APK AFTER the check (`continue-on-error`; falls back to the committed `assets/spam-model.json`).

## Not done
- **Model updates from GitHub Releases (A7)**: not built. The repo is meant to be private; Releases cannot be downloaded without a login. Needs the user's decision (ship the model in each build, or host only the model file in a small public repo).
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
