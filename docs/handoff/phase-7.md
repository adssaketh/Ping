# Phase 7: performance and release (in progress, 11 Nov 2026)

## Done
- **Bottom bar redesign** (approved 10 Nov; before Phase 7 proper): liquid pill, icons-only shrink while scrolling down, grows at once when scrolling up (direction, not idle), reports its full height always (tested). Renders checked light/dark; stretch frame and phone smoothness NOT measured. User confirmed it feels good (11 Nov).
- **R8 + resource shrinking** on release (`proguard-rules.pro`, `-dontobfuscate` so Logs traces stay readable). Both release APKs build (prod 4.6 MB). No reflection or name-based resource lookups of the app's own code (checked).
- **CI:** `native-release-smoke.yml` (signed minified prod APK on an emulator: alive, no crash, OTP notification), `native-messaging.yml` role grant now retries. User reported messaging, build and migration green; the smoke test result was not reported yet.
- **Docs:** README, ANDROID_BUILD_GUIDE, SIGNING (Paddhu pins the key; keytool command) rewritten for the native app. `docs/regression-checklist.md` for the phone.
- **Benchmarks (this step):** module `native/benchmark` (only with `-Pbenchmarks`, so normal builds never see it): `BaselineProfileGenerator`, `PingBenchmarks` (cold start, inbox scroll, tab switch, chat open, each with and without the profile), `Flows`. Workflow `native-benchmark.yml` (manual start). App: `profileable shell` in the manifest, `profileinstaller` dependency.
- Repo made private by the user (11 Nov). Verified: Ping 404 for logged-out visitors; Paddhu repo still public.

## Verified here
Dev 405 tests green and prodRelease builds with the new manifest/dependency; benchmark module compiles with `-Pbenchmarks`.

## Not done
- The Baseline Profile itself: the generator has never run. No `baseline-prof.txt` is committed yet, so the release APK has no profile. Run **native-benchmark** (Actions > Run workflow), download `benchmark-output`, commit `baseline-prof.txt` as `native/app/src/main/baseline-prof.txt`.
- Benchmarks have never run. The flows use screen positions and visible labels (no test tags on purpose): the chat-open click assumes the Latest card sits at ~35 % of screen height; unknown whether it works on the CI emulator.
- No comparison with the old build on the phone (the old Ping cannot be benchmarked this way); judged by feel.
- Remaining parity gaps (all device-only), the switch-over itself (checklist), `INCLUDE_FIXED_DEPOSITS` flip after the phone test, merging branches (Paddhu first).

## Unknown
- Whether the minified app starts and handles an SMS (smoke test not reported yet).
- Whether the emulator accepts the benchmark flags (`suppressErrors`) and the pulled path `/sdcard/Android/media/com.ping.sms.benchmark` (standard location, not confirmed on this setup).
- Real migration of the old app's data on the user's Android 17 phone.

## Next chat must verify
Smoke test result; benchmark workflow run and the profile file; then the switch-over with `docs/regression-checklist.md`.
