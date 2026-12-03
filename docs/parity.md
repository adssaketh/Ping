# Parity tracker

> The old web app and its generator scripts were removed on 3 Dec 2026. Notes below that mention `src/` or `android/` describe history; find that code under tag `V2.2` or in git history.

Status: **not started** / **built** (compiles, not compared) / **verified** (compared with the screenshot or measured on the phone).
Nothing is "verified" in Phase 1: no screen of the native app has been run on the phone yet.

| Screen / component | Old source | Native | Status | Notes |
|---|---|---|---|---|
| Theme: System/Light/Dark + Material You | `dynamicColor.ts`, `ThemePicker.tsx` | `theme/` | built | Colour maths proven by golden tests; visual check on phone pending |
| Fonts | `index.css:85` | `PingFonts` | built | Same stack, system font (One Sans on the user's phone); device-checked with the Font check screen |
| Icons (69 lucide) | lucide-react 0.546 | `ui/icons` | built | Generated from the same SVG data |
| Avatar circle + colour hash | `AvatarCircle.tsx`, `smsUtils.ts` | `AvatarCircle` | built | Hash/initials golden-tested (236 + 9 cases); matches screenshots (AX purple, JD orange, VM brown, JA indigo) |
| Skeleton + top progress | `Skeleton.tsx` | `Skeleton.kt` | built | |
| Press feedback | `index.css:104` | `PressFeedback.kt` | built | |
| Shadows | Tailwind | `CssShadow.kt` | built | blur->radius mapping unverified |
| Bottom tabs | `BottomTabs.tsx` | `BottomTabs.kt` | **redesigned (approved 10 Nov 2026)**: liquid pill, icons-only shrink while scrolling; built, rest/half/compact renders checked (light, dark); stretch frame and smoothness NOT checked, phone needed | Reports its full height always (tested); animates only in layout/draw |
| Collapsing top bar + logo | `TopSearchBar.tsx`, `.topbar-*` | `TopBar.kt` | built | Real text field (clear X, focus ring, hold-open, expand-and-focus) built in 3b; look not yet checked on the phone |
| Bar collapse thresholds | `ConversationList.tsx:258` | `BarCollapse.kt` | built | |
| Sheet scaffold | `ConversationActionSheet.tsx:178` | `Sheet.kt` | built | Predictive back in Phase 3 |
| Glass bars (blur, tint, saturate, rim) | `index.css:344` | `Glass.kt` | built | **Frame-time check on phone required** |
| Edge fade / blur strip | `InboxColumn.tsx` | `ui/components/EdgeEffect.kt` | built, shared by inbox and chat; fade verified in renders, blur NOT verified (JVM cannot blur) | Phase 3a |
| Onboarding (first-launch setup, also from Settings > Setup guide) | `OnboardingFlow.tsx` | `ui/onboarding/`, `platform/SetupPermissions.kt` | built; all 8 steps rendered light + dark; rules tested (steps, skip, summary, blocked-permission logic); NOT on the phone | `checkDefaultSmsApp` after finish waits for Phase 4 (default-SMS role) |
| Inbox: latest card, list, FAB, history, pager, bars | `ConversationList.tsx`, `InboxColumn.tsx` | `ui/inbox/InboxScreen.kt` | built; light/dark/empty/loading/history/glass renders look right; pager swipe, FAB hide, glass frame times NOT yet run on a phone | Phase 3a |
| Chat view, its overflow menu, the conversation-details dialog | `ChatView.tsx` | | REDESIGNED (Appendix E): approved 8 Nov 2026; now WIRED to Room (`ChatScreen`, `ChatController`, `ChatFeed`); the wired screen has no render yet and has not run on a phone; link, schedule and full message sheets are stand-ins until 3b | Phase 3a |
| Search bar results (chats, messages, date banner, older hint) | `SearchResults.tsx` | `ui/search/` | built | rules tested, JVM renders; not on the phone |
| New conversation panel | `NewChatModal.tsx` | `ui/newchat/` | built | rules + data action tested, renders; not on the phone |
| Conversation / message action sheets | `ConversationActionSheet.tsx`, `MessageActionSheet.tsx` | `ui/sheets/ActionSheets.kt` | redesigned (Appendix E7) | rules tested, renders |
| Link sheet, schedule sheet | `LinkSheet.tsx`, `ScheduleModal.tsx` | `ui/sheets/LinkAndScheduleSheets.kt` | redesigned (Appendix E7) | two schedule-picker bugs fixed on purpose (see handoff) |
| History sheet ("Show more") | `HistorySheet.tsx` | `ui/sheets/HistorySheet.kt` | built | rules tested, renders |
| Settings (all sections) + theme picker | `SettingsModal.tsx`, `ThemePicker.tsx` | `ui/settings/` | built; light and dark renders compared with settings-01..08 by eye (layout, colours, spacing match); not on the phone | backup / restore / clean OTPs / set default / send to Paddhu show a "later phase" message |
| Logs | `LogsModal.tsx` | `ui/info/`, `platform/AppLog.kt`, `NativeLogs.kt` | built; rules + in-app log tested, render; not on the phone | crash file, exit reasons and logcat read on the phone only |
| Open source & credits | `CreditsModal.tsx` | `ui/info/InfoPanels.kt` | built, render checked | "Built with" list changed to the real Kotlin stack |
| Privacy Policy | `PrivacyPolicyModal.tsx` | `ui/info/InfoPanels.kt`, `PolicyText.kt` | built, text copied as is, render checked | text must change in Phase 6/7 (network use), see handoff |
| Profile / business picture editor | `ProfilePhotoEditor.tsx` | `ui/photo/` | built; crop maths and saved picture tested; dialog not rendered, gestures NOT on a phone | |
| In-app notification banner | `NotificationBanner.tsx` | `ui/banner/` | built, rules tested; shows only once Phase 4 calls `graph.banner.show` | not rendered |
| Profile menu + folder chip | `TopSearchBar.tsx:182` | `ui/profile/ProfileMenu.kt`, `ui/inbox/FolderViews.kt` | built | counts tested; Settings, Privacy, Credits and the picture editor now open the real screens |
| Starred / Archived / Spam / Blocked views | `ConversationList.tsx` | `ui/inbox/FolderViews.kt`, `InboxScreen` | built | filled by `SpamEngine` (Phase 5) |
| Tablet side-by-side | `App.tsx` | `ui/tablet/`, `AppRoot` | built (list 360/400/420/460 dp, empty pane, chat fades in); NOT rendered or tried on a tablet | the old code has NO third pane (see handoff) |

## Phase 2 (data layer: logic, no screens)

| Logic | Old source | Native | Status | Notes |
|---|---|---|---|---|
| Categorise message / thread | `smsUtils.ts` | `domain/Categorizer` | verified (JVM) | 5,733 + 142 golden cases; **emulator run pending** (Android regex engine) |
| Transaction / fixed-deposit rule (one copy) | `smsUtils.ts`, `PaddhuShare.java` | `domain/TransactionDetector` | verified (JVM) | TS and Java differ on no-break spaces; follows JS |
| Paddhu SMS id | `PaddhuInbox.smsId` | `domain/PaddhuIds` | verified (JVM) | 960 golden ids from the Java |
| Date formats | `smsUtils.ts` | `domain/DateText` | verified (JVM, icu4j) | reproduces the screenshot strings; **phone ICU unverified** (Data check screen) |
| Contact search / date search | `contactSearch.ts`, `dateSearch.ts` | `domain/ContactSearch`, `DateSearch` | verified (JVM) | 73 contact + 80 date queries |
| Room schema, DAOs, outbox | `SMSContext.tsx`, `PaddhuInbox.java` | `data/db` | built + Robolectric-tested | schema v1 exported |
| Provider / contacts access, SIM ids, years | `PingSmsPlugin.java` | `data/sms` | built | **device only**: not testable on JVM |
| Sync (incremental) | `syncDeviceSmsAndContacts` | `SmsSyncer` | tested with a fake phone | real provider unverified |
| One-time migration | n/a | `data/migration` | tested with synthetic data | WebView read **unverified**; emulator job written, never run |
| Read-only `dev` writer | master prompt A1b | `ReadOnlySmsWriter` | tested | |
| Bottom tab bar | `BottomTabs.tsx` | `ui/components/BottomTabs.kt` | **changed on request (10 Nov 2026)**: badge no longer clipped at the top; bar 84 dp tall (a conversation row) instead of ~67 dp; render checked, not on the phone | |
| App-icon shortcuts | `shortcuts.xml`, `MainActivity.java`, `App.tsx` | `platform/Shortcuts.kt`, `res/xml/shortcuts.xml` (per flavor) | built, rules tested | device only: that the launcher shows them |
| Notification grouping | n/a (new, decided 10 Nov 2026) | `Notifier`, `ReceiveRules` | built, tested | device only |
| Add to Paddhu (notification, long-press) | `SmsReceiver.java`, `sendMessageToPaddhu` | `PaddhuShare`, `PaddhuSingle`, `Notifier` | built, JSON and ids tested; `dev` is a dry run | real hand-over: Phase 7 |
| Backup / restore | `saveBackupFile`, `restoreSmsFromJson` | `data/backup/*`, `LegacyState` | built, tested (round trip, old-app file, batches, refusals); restore MERGES instead of replacing | device only: real provider read/write |
| Scheduled send in background | n/a (new) | `ScheduleAlarm` | rules tested | device only: alarm firing |
| SMS Delivery Reports switch | ignored by the old app | `SendRules`, `PlatformMessageSender` | now real, tested | |
| Spam scoring (tokenizer, scorer, sensitivity, learning) | `src/spam/*.js`, `classifier.ts`, `SpamFilter.java` | `domain/SpamScorer`, `SpamRules`, `data/spam/SpamEngine` | verified (JVM): 8 golden tests against the old JavaScript, 237 invented texts | Android regex engine: emulator run not yet done |
| Spam in inbox, chat banner, menus, link warning, receive path | `SMSContext.tsx`, `ChatView.tsx`, `ConversationActionSheet.tsx` | `InboxStore`, `ChatController`, `ConversationSheetHost`, `ReceivePipeline` | built, Room-level tests (10) | device only: quiet notifications, real inbox |
| Business logos in avatars (A6, new in 6c) | none in the old app | `data/logo/`, `domain/BrandTable.kt`, `AvatarCircle(logo=)`, `ui/components/LogoState.kt`, `assets/logos/` | built; rows + latest card rendered light and dark (`build/renders/logo-*.png`); NOT on the phone | order: your business picture / contact photo, then bundled logo, then Logo.dev, then Google favicon, then initials |
| Settings: Fetch business logos + Clear logo cache | new rows in Message Organization | `SettingsScreen.kt` (`OrganizationCard`) | built; styled like the rows around them; not on the phone | switch only controls the online lookup; bundled logos always show |



## Decisions by the owner (11 Nov 2026)
- "Request Permissions" and "Sync Contacts" are NOT in Settings on purpose (the owner asked for them to be removed earlier). Not a parity gap.
