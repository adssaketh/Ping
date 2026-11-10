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
