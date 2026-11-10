# Phase 4 handoff

## 4a (10 Nov 2026): receive path and notifications

Done (compiles for dev and prod; **287 unit tests pass on each flavor**, 0 failures):
- `platform/SmsReceiver` (port of `SmsReceiver.java`; `goAsync`, 9 s limit) -> `ReceivePipeline`: store in the phone's inbox (prod only), system notification at once, `SyncController.syncNow()`, then in-app banner and chime when the app is open.
- `platform/ReceiveRules` (pure, tested): channels `ping_sms_channel_v2` / `ping_sms_spam_channel`, texts, notification id, SIM from "subscription" else the framework extra, quiet = spam or blocked, banner and chime rules, 24 h OTP expiry.
- `platform/Notifier`: same channels, importance, vibration, private lock-screen visibility, sound, title ("Possible spam · sender" when quiet), BigText, "Copy OTP <code>" button. `extraActions` is where 4c adds "Add to Paddhu".
- `platform/CopyOtpReceiver` (sensitive clipboard flag, cancels the notification, toast), `MmsReceiver` (stub, as before), `Chime` (the Web Audio chimes computed as samples; tested), `OtpCleaner` (auto-delete OTPs after 24 h; nothing is deleted in dev), `AppForeground`, `SpamCheck` (stand-in returning false until Phase 5).
- Manifest: SMS_DELIVER and WAP_PUSH_DELIVER receivers and CopyOtp in `main`; `dev` removes the two receivers.
- `dev` only: `DevTestSmsReceiver` pushes a made-up text through the real pipeline (notification, banner, chime) without writing to the phone. Termux:
  `am broadcast -n com.ping.sms.dev/com.ping.sms.platform.DevTestSmsReceiver -a com.ping.sms.dev.TEST_SMS --es sender AX-AXISBK-S --es body "Your OTP is 482913"`
  (exported without a permission, dev build only; any app on the phone could trigger a fake notification.)

Fixed while verifying: the `dev` manifest comment contained `--es`, illegal in an XML comment; the manifest merger failed. Comment rewritten.

Behaviour kept on purpose: the notification's Copy OTP button ignores the "Show Copy OTP" setting, as the old receiver did.

Not done in 4a: hand-over to Paddhu on receive (hook `afterStored`, Phase 6), "Add to Paddhu" button (4c), spam model (Phase 5), notification grouping (the old receiver did not group; the master prompt mentions it: needs your decision, see chat).

Unknown / needs a real device (cannot be proven in `dev`): that SMS_DELIVER reaches the receiver, the real notification look, heads-up behaviour, sound, lock-screen privacy, the 9 s limit under load.

Sandbox note: the sandbox's JDK needs `-Djavax.net.ssl.trustStore=/etc/ssl/certs/java/cacerts` (and the same in JAVA_TOOL_OPTIONS for Robolectric) because of the proxy certificate.

## 4b (10 Nov 2026): sending, reports, scheduled send, default-SMS role

Done (compiles for dev and prod; **302 unit tests pass on each flavor**, 0 failures; 15 are new):
- `platform/SendRules` (pure, tested): SIM choice (`resolveSubscriptionId`), delivery report on the last part only, the sent / delivered / failed rules of `SmsStatusReceiver.java` (any failed part fails the whole text; "sent" only from the last part; a failed delivery report only changes the phone's status column), message id `m-<ms>-<5 chars>`, respond-via-message recipient and text, which scheduled texts are due.
- `platform/SmsSending` (port of `SmsSender.java`): chooses the SIM, writes the OUTBOX row (works only while Ping is default), multipart, report intents. `platform/SmsStatusReceiver` updates the phone's store and Ping's own copy (`advanceStatus`: never backwards, failed and delivered are final). `platform/HeadlessSmsSendService` = respond via message.
- `platform/PlatformMessageSender` (the `prod` `MessageSender`): the text shows as "sending" at once, goes to the radio, becomes "sent" when handed over, "failed" when it cannot be (no SEND_SMS permission, radio error). Chime on send follows the "SMS Audio Chime" setting. Scheduled texts: `releaseDue` every 2 s while the app is open (old ticker), "Send now" releases one; neither ever sends twice. `dev` uses `ReadOnlySender` (everything answers "Not available in the test build", the ticker does not run).
- `platform/DefaultSmsRole`: `isDefault` (package check or role held, like `isPingDefaultSms`) and the request intent. Settings > "Set as default" now opens Android's role dialog in `prod` (toast "Ping is now your default SMS app!" when it succeeded); in `dev` it says "Not available in the test build".
- Manifests: `HeadlessSmsSendService` and `SmsStatusReceiver` in `main`, removed in `dev`; the SEND / SENDTO / VIEW filter for `sms:`, `smsto:`, `mms:`, `mmsto:` is in `src/prod` only. Verified in the merged manifests.

Behaviour kept on purpose (read from the old code):
- **"SMS Delivery Reports" switch does nothing**: the old sender never read it and always asked for a delivery report on the last part. Same now. (Decision for the user: make the switch real, or leave it.)
- Scheduled texts are released only while the app is open (a 2 s ticker), as before. A text scheduled for 6 am goes out when Ping is next opened after 6 am. (Decision for the user: add a background alarm as a new feature?)
- No SIM picker: a text goes out with the conversation's SIM (the one of its last incoming text), else the phone's default SMS SIM.
- Ping's own copy of a sent text is dropped by the next sync while Ping is default (`pruneSentCopies`, Phase 2).

New (small, invisible): status reports now reach Ping's database even when the app is closed; the old app only updated the screen while it was open.

Not done: emulator instrumented tests in CI for receive / notify / send / status / role (master prompt Phase 4; planned for 4c); launch shortcuts, backup / restore, wireless emergency alerts, "Add to Paddhu" button, notification grouping decision (4c).

Unknown / needs a real device (cannot be proven in `dev`): that Android shows the default-SMS dialog, that texts leave through the right SIM, that sent and delivered reports arrive, respond-via-message from the call screen, OUTBOX rows in the phone's store. All wait for the `prod` build (Phase 7).

Sandbox note: this sandbox has 4 GB and one core: run Gradle with `-Dorg.gradle.jvmargs="-Xmx2g" -Dorg.gradle.parallel=false -Pkotlin.compiler.execution.strategy=in-process`; the 3 GB default killed the daemon.

## 4c (10 Nov 2026)

Decisions by the user: notification grouping YES (new); \"SMS Delivery Reports\" switch REAL; scheduled texts go out in the background (new alarm); no new Settings features; Settings cleanups applied (see parity.md); bottom bar taller (84 dp) and badges unclipped.

Done: shortcuts (4, per-flavor resource files because resources cannot use the applicationId placeholder); grouping with a silent summary per group (messages / spam); \"Add to Paddhu\" on the notification (`dev`: logs the JSON, never contacts Paddhu) and on long-press (old toasts, `createdAt` only on this path); delivery-report switch read at send time (off = text stays \"sent\"); background alarm (inexact `setAndAllowWhileIdle`, rescheduled from the database, boot receiver only starts the process; removed in `dev`); backup (format v3 unchanged, streamed) and restore (streamed, batches of 500, state MERGED by id else sender, stars matched by time + text); `LegacyState` is now the one mapping for migration and restore.

Found: Wireless Emergency Alerts was only a stored switch in the old app (nothing native). The switch is removed from Settings; the stored value is kept.

Not done: emulator instrumented tests in CI (receive / send / status / role); date-range \"Send to Paddhu\" (Phase 6).

Unknown / device only: launcher shortcuts, real notification grouping look, alarm firing with the screen off and its delay, real restore into the phone, restoring on a different phone (thread ids differ: matched by sender).

## 4d (10 Nov 2026): emulator tests in CI

Written, compiled (`compileProdDebugAndroidTestKotlin`), **NEVER RUN**:
- `native/app/src/androidTest/.../MessagingEmulatorTest.kt` (10 tests, in name order, skipped unless `-e messaging 1`): default role held; two injected texts stored in the phone's inbox; notification with "Copy OTP 482913"; bank notification with "Add to Paddhu"; both under one group summary; Ping's own copy shows the conversation and unread count; Copy OTP dismisses its notification; a sent text leaves "sending" (sent or delivered); a due scheduled text is released through `ScheduledSendReceiver` without the app open; backup contains the phone's messages and restoring it adds nothing twice.
- `.github/workflows/native-messaging.yml`: builds `prod` debug + test APK, grants permissions, makes Ping the default SMS app with `cmd role add-role-holder`, injects two texts with `adb emu sms send` (a real SMS_DELIVER), runs the tests, expects `OK (10 tests)`, uploads output and logcat.

Unknown until the first run: that `cmd role add-role-holder` works on the runner's emulator image; that `adb emu sms send` reaches Ping as default app; that the emulator modem reports "sent" (t08/t09 accept sent or delivered only); notification text and button titles as the emulator renders them. A failure here says which step to look at; it is not yet proof of a bug in the app.
Not covered by any test: shortcuts shown by a launcher, alarm firing in deep sleep, SIM choice, respond-via-message, delivery reports to the carrier.
