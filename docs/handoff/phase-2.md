# Phase 2 handoff: data layer, SMS access, migration

Branch `native-rewrite`. Logic and data only; no screen changed except a throw-away "Phase 2 data check" (Phase1App > Home), removed in Phase 3.

## What exists
- `domain/`: `JsRegex` (JS regex semantics on any engine), `Phone`, `Categorizer`, `TransactionDetector` (ONE copy of the TS + Java rules), `PaddhuIds`, `DateText`, `DateSearch`, `ContactSearch`.
- `data/db/`: Room v1 (`schemas/.../1.json` committed): conversation, message, contact, picture, spam_sender, spam_learned, loaded_year, paddhu_outbox + DAOs. Ids keep the old formats.
- `data/sms/`: `TelephonySmsSource` (read, years, ContentObserver, `sub_id`), `PhoneContactsSource` (+ photos), `SmsWriter` (`ProviderSmsWriter` prod / `ReadOnlySmsWriter` dev), `SmsSyncer` (incremental), `SmsRepository`, `ContactRepository`.
- `data/settings/SettingsStore` (DataStore; defaults = DEFAULT_SETTINGS).
- `data/migration/`: `LegacyImporter`, `AndroidLegacyStorage` (hidden WebView on `https://localhost` + SharedPreferences). See `docs/data-sources.md`.
- `AppGraph`/`PingApplication`: hand-wired; writer chosen by `BuildConfig.READ_ONLY`.
- Tests: **102 pass on dev+prod unit runs** (51 distinct): golden vectors generated from the original TS and Java (`tools/golden/gen-golden-phase2.mjs`, corpus is synthetic), Robolectric tests for Room, sync, repositories, outbox, settings, migration. androidTest: the same golden tests with `android.icu`, plus `MigrationEmulatorTest`.
- CI: `native-build.yml` regenerates the Phase 2 goldens and fails on any diff; `native-migration.yml` = emulator proof of old->new (**never run**).

## Done / Not done / Unknown / Next chat must verify
**Done:** everything above compiles for dev and prod; unit tests green; permissions checked with aapt2 (dev read-only, prod full).

**Not done:**
- Nothing run on a device or emulator (none in my sandbox). Delivery logic of the outbox (Phase 6). OTP, send/receive, notifications (Phase 4). Spam scoring (Phase 5).
- `instrument.ts` (account/card labels on transaction chips) is not ported: not in the Phase 2 list; Phase 3 needs it.
- `calculateSmsCount`, `linkify`, `extractOtpCode` not ported (Phases 3/4).
- Room migrations: none yet (v1); the schema is exported so tests can start at v2.
- No Baseline Profile / benchmarks (Phase 7). The sync recomputes categories per changed thread; its cost on a big inbox is unmeasured.
- Not pushed (see below).

**Unknown:**
1. Reading the old localStorage from a hidden WebView on Android 17 (origin and persistence assumed from capacitor.config.json).
2. Whether the old debug build exposes DevTools for the seeding script.
3. Android's regex engine gives the same answers as JS on the corpus (JsRegex is meant to guarantee it; the emulator run proves it).
4. Phone ICU date output (AM/PM case, narrow no-break space). `DateText` pins Chromium's look: plain space, lower-case am/pm for en-IN (evidence: golden + screenshots; other locales unverified).
5. Whether the old sync really reset pins/archives/blocks of business senders (see finding 3).

**Next chat must verify:** (a) both CI workflows green on GitHub, in particular the emulator migration job; (b) on the phone, Ping Dev > Phase 2 data check: steps 3-5, "Same again" must write 0, date samples; (c) pin a bank sender in the OLD Ping, reopen it, report whether the pin survives.

## Findings that change the master prompt / earlier assumptions
1. All Ping-owned data is in six WebView localStorage keys + three SharedPreferences files; no IndexedDB.
2. The TS and Java `isTransactionSms` disagree (no-break space: JS `\s` yes, JVM `\s` no; Android ICU yes). Kotlin follows JS. Java-only paths (notification button, auto-send) will now accept such messages: tell me if you want the opposite.
3. Reading the code: the old sync carried pins/archives/blocks/drafts over only for phone-number conversations (`previousByDigits`), so for business senders they probably reset at every sync. The new sync keeps them by conversation id. **A behaviour change; unverified bug.**
4. Old behaviours kept on purpose: "Mark as unread" is overwritten at the next sync; message types other than 2 (e.g. drafts) count as received.
5. Room mirrors the phone's messages (rebuildable cache, never the source of truth). Years loaded with "Show more" now stay in the mirror.
6. `dev` cannot migrate (different package): its migration is a no-op by design.

## Termux (when you have the files)
```bash
cd ~/Ping || { git clone https://github.com/adssaketh/Ping.git ~/Ping && cd ~/Ping; }
git fetch origin && git checkout native-rewrite 2>/dev/null || git checkout -b native-rewrite
git pull --ff-only origin native-rewrite 2>/dev/null || true
# from the bundle I gave you:
git fetch /sdcard/Download/ping-native-rewrite-phase2.bundle native-rewrite && git merge --ff-only FETCH_HEAD
git push -u origin native-rewrite
```

## Confirmed by the user (7 Nov 2026)
- Old Ping: a pin on a business sender does NOT survive a reopen. The bug is real. The new sync keeps pins, archives, blocks and drafts by conversation id, a deliberate fix. Parity checks must not "restore" the old behaviour.
- TS vs Java transaction rule: Kotlin follows the TypeScript (JS whitespace semantics). Java-only paths (notification button, auto-send) will now accept messages with no-break spaces. Accepted.

## Phone check of Ping Dev (8 Nov 2026, user's phone, dev build from CI run #9)
- Contacts: 781 read -> 532 stored (same person+number twice merged), 148 photos, 1.7 s. Inbox: 200 read in 0.39 s; 74 conversations (transactions 14, services 57, personal 3). Phone holds about 11,300 messages over 2018-2026.
- Found: "Same again" wrote 1 update + 1 recompute at every sync. Cause: the oldest message of a full 200-window was outside the compared window, so it counted as new each time. Fixed (`SyncWindow.limited`; regression test `aFullWindowSettlesToZeroWrites`, which fails on the old code).
- Still to check after the fix: step 5 all zeros; date samples (not in the screenshot).
- The write test only hit the "message not found" branch; the read-only guarantee is proven by `theTestBuildChangesNothingOnThePhoneNorInTheMirror` (JVM) and by the dev manifest.

## Emulator migration run on 1ca656d (8 Nov 2026)
- Reached the real test: old app installed, seeded through DevTools (7 localStorage keys, 2 preference files), new `prod` APK installed over it (same key), `MigrationEmulatorTest` ran.
- It failed: outcome "Migrated" but 0 of 3 conversations. Reading: the SharedPreferences were found, the web storage read empty. Likely cause: the seed script force-stopped the old app 2 s after `setItem`; Chromium commits localStorage later. Not yet proven (the hidden-WebView read itself is still unverified).
- Fixes: the seed script waits, backgrounds the app, force-stops and then checks the data is on disk (fails loudly otherwise); the test prints what the WebView sees before importing and checks the report counts.
- Importer flaw found and fixed: old preferences with NO web data used to be "Migrated" (marked done, nothing imported). Now `Failed`, nothing written, retried at the next launch (test `preferencesWithoutAnyWebDataAreNotTrusted`).

## Emulator migration run on ec0d9e9: the WebView read WORKS
- Hidden-WebView read of the old localStorage proven on an emulator: settings, profile photo, spam lists, loaded years, Paddhu outbox (from SharedPreferences) all arrived.
- conversations / messages / contacts / contact photos / business photos came back empty. Cause (test fixture, not the importer): the old app flushes its in-memory (empty) state to those keys when hidden (`useDebouncedPersist`, `visibilitychange` + `pagehide`), overwriting the seeded data. Settings is not written that way, so it survived.
- Fix: the seed script write-protects the seeded keys inside the old page (`Storage.prototype.setItem` guard) and checks for a seeded-only id on disk.
- Side finding: this old-app behaviour also means the real migration must read BEFORE the old app could run again; it does (the first launch of the new app after the update).

## Emulator migration test: GREEN (8 Nov 2026, run #7 on 17903da)
Old Ping (debug build) seeded with synthetic data through DevTools -> new `prod` APK installed over it with the same key -> `MigrationEmulatorTest` imported via the hidden WebView + SharedPreferences and compared every item: green. Proven on an emulator (API 34); still to do on the real phone in Phase 7.
Added afterwards (not yet run): the same emulator job now also runs the golden tests on Android's regex engine and `android.icu` (`-e package com.ping.sms.domain`). A failure there would show a real Android-vs-JVM difference (e.g. CLDR date strings).

## Phone check after the sync fix (8 Nov 2026, user's phone, Ping Dev "Phase 2 data check")
- Step 5 "Same again": SyncStats(inserted=0, updated=0, deleted=0, conversationsRecomputed=0), "OK, nothing written". The sync bug is fixed on the phone.
- Dev guarantees: flavor dev, package com.ping.sms.dev, read-only true, only READ_SMS and READ_CONTACTS granted; the delete of a missing message returned Failed(message not found).
- Timings: contacts 294 ms, first inbox read 162 ms, second 106 ms, years 48 ms, settings 7 ms. 74 conversations, 201 messages mirrored, 532 contacts, 148 photos.
- Date samples (en_IN, Asia/Kolkata, reference 8 Nov 2026): today "7:52 am", yesterday "Yesterday", 3 days ago "Thu", 40 days ago "29 Sept", 400 days ago "4/10/25", full "Sun, 8 Nov, 12:10 pm".
  Checked against `formatConversationTime` in smsUtils.ts: every branch matches the rule. "7:52 am", "Thu" and the d/m/yy shape also match the old-app screenshots.
  NOT verified against the old app: "29 Sept" (no old screenshot of a 7-to-365-day-old date; Chromium en-IN might print "Sep" or "Sept"). Phase 3 must compare with the old Ping once.
- Fresh dev install shows defaults only (settings and flags are defaults; dev cannot migrate). autoDeleteOtps24h=false matches DEFAULT_SETTINGS (the old phone has it switched on by the user).
