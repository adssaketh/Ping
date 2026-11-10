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
