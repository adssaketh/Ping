# Phase 3 handoff: screens (in progress, split into 3a / 3b / 3c)

Split agreed with the user (8 Nov 2026): 3a = app shell, back stack, inbox, chat view (+ unported helpers); 3b = search, new chat, action sheets,
link/schedule sheets, profile menu; 3c = settings, theme picker, photo editor, business pictures, logs, credits, privacy, onboarding,
notification banner, tablet panes, removal of the Phase 1/2 throw-away screens.

## 3a so far
- Ported with golden vectors from the old TypeScript: `Instrument` (+ `KnownAccountsData`; the user's own account names were generated into it until Phase 5, now PRIVATE and loaded from a git-ignored file, see docs/private-accounts.md; repo must stay
  private: user decision 8 Nov 2026), `Linkify`, `SmsCount`, `OtpExtractor`. CI regenerates them (`gen-golden-phase3.mjs`) and fails on any diff.
- `ui/inbox/InboxRules`: `matchesFilter`, the "featured" (Latest card) pick, pinned split, empty-state texts. These were React code, so the tests
  encode the rules as READ from the code (not golden vectors).
- `ui/inbox/InboxCards`: `ConversationRow`, `CategoryChip`, `LatestMessageCard` (with the One-time code box), `SectionLabel`. `PingText` (Tailwind sizes
  and line heights), `PingIcon(filled = true)` for lucide's `fill-current`.
- Screens can now be rendered to PNG on the JVM (`InboxRenderTest`, Robolectric native graphics, `native/app/build/renders/`). Rendered with the
  JVM's Roboto, so glyph widths differ from the phone's One Sans; layout, colours, sizes and shadows can be compared.
- Throw-away `ui/phase1/InboxPreviewScreen` (Home > "Inbox rows preview (3a)") shows rows and the card on invented data, with a tab switcher.

## Findings
1. Master prompt Appendix D is wrong on one point: the Latest-card conversation is left out of the list in EVERY tab, including All
   (`others = list.filter(c => c.id !== featuredId)`; the screenshots agree). The new code follows the code.
2. Compose's `dropShadow` is painted under translucent fills, a CSS `box-shadow` is not painted inside its box. The Latest card hid it by putting
   the screen colour under its translucent fill. Any other translucent surface with a shadow needs the same (check the glass bars in 3a).
3. The chat list pager (swipe between tabs with springs, neighbours rendered while dragging) and the edge fade/blur strips are still to build.
4. Chip colours: Tailwind v4 OKLCH converted to sRGB (clamped). A wide-gamut screen could show them slightly more saturated; unverified.
5. Row spacing is `space-y-0.5` (2 dp) between rows: measured on the user's screenshot (78 dp pitch), now applied.

## Not done yet in 3a
App shell and back stack, the real InboxScreen (LazyColumn with bars, FAB hide on scroll, history card, skeletons, pager), chat view.
Nothing of Phase 3 has run on a device yet; the preview screen is the first thing to install.

## Decisions of 8 Nov 2026 (user)
- **Chat view, its overflow menu and the conversation-details dialog are redesigned** (master prompt revision 2, Appendix E). First step of the next chat:
  build them on invented data, render PNGs (light and dark), show the user, ask the five questions of E8, wait for approval, only then wire data.
  Old screenshots of the chat (header with mono subtitle, big bubbles with time inside, quick replies for every sender, plain menu,
  "Active Cellular" dialog) are the "before"; they are NOT to be rebuilt.
- **Ping is private** (repo private, family use only, no store release). Dropped: Indus Appstore text and listing work. GPL `LICENSE` and the dataset
  credit stay. `KnownAccountsData.kt` no longer holds real account names (removed in Phase 5, repo is public until the app is finished): the table is private and loaded from a git-ignored asset.
- Phase 3 is split: 3a shell + inbox + chat, 3b search / new chat / sheets / profile menu, 3c settings and the rest.
- The call button in the old chat only showed a toast. The redesign makes it a real dialer intent for phone-number threads (hidden for business senders).

## Next chat must verify (3a)
1. The step-3 bundle was pushed and "Build native Ping (Kotlin)" is green on the newest commit (the CI also regenerates the Phase 3 golden vectors).
2. The user installed the dev APK and looked at Home > "Inbox rows preview (3a)" (rows, chips, pin badge, Latest card, Copy OTP) in light and dark.
3. Phase 2 leftovers: the emulator job running the golden tests on Android's regex and ICU; "29 Sept" vs "29 Sep" for a date 7 to 365 days old in the old Ping.

## Chat redesign checkpoint (8 Nov 2026): APPROVED by the user
Built on invented data in `ui/chat/ChatRedesign.kt` + `ChatPreview.kt`, rendered by `ChatRenderTest` (light and dark, `native/app/build/renders/`).
Decisions (E8): (a) sent bubbles filled accent; (b) times outside the bubbles, tap to reveal; (c) call button opens the real dialer (`ACTION_DIAL`, phone-number threads only);
(d) KEEP all day chips: Today, Yesterday, "Sat, 7 Nov" (this year), "7 Nov 2025" (older); (e) restyle message action, link, schedule and inbox long-press sheets to match (3b).
Look approved: chat (person + business thread), overflow menu, details sheet.
Known small items: pressed-bubble ring shrinks the bubble (tidy when wired); header/composer are solid in the renders, glass + edge fade/blur strips come with the wiring.
Still to do in 3a, in order: app shell + back stack (MainActivity hosts the real app, SLIDE_MS 320), real InboxScreen, chat wired to Room (grouping within 5 min, day chips, jump-to-message flash, schedule, drafts, spam banner, delivery status, OTP copy).
No `docs/` back-stack source was found at `src/utils/backStack.ts`: locate the old back-stack rules (`App.tsx`) before building the shell.

## Chat bars: glass + scroll edge effect (8 Nov 2026, user request)
User asked for the same glass transparency and scroll edge effects on the header and the reply bar as on the inbox bars. Done in the preview:
`ui/components/EdgeEffect.kt` (shared with the inbox, literal port of `.edge-mask` + `BlurStrip` + the hide/full formulas of `InboxColumn.tsx`),
glass header and composer through `pingGlass`. Fix in `Glass.kt`: `clip(shape)` before `hazeBlur` (the blur was drawn as a rectangle; also affects BottomTabs/TopBar).
Preview uses the user's settings values (glass 67 %, blur Soft, edge on, Fade + blur, Medium/Medium). NOT verified on a phone: the JVM render cannot draw the blur itself
(RenderEffect), only tint, rim and fade. Frame times with glass over the chat list must be checked on the phone.

## 3a, second part (8 Nov 2026): shell, real inbox, wired chat

Done (compiles for dev and prod, **127 unit tests pass on each flavor**):
- `ui/nav/BackLayers` = port of `src/backStack.ts` (the file is `src/backStack.ts`, NOT `src/utils/`): newest layer closes first, order by activation. `NavState` (active chat, tab, tab hint, search, jump id).
- `ui/AppRoot`: theme, inbox + chat pane (SLIDE_MS 320, inbox shifts 32 dp and stops painting 60 ms after the slide), predictive back for the chat (follows the finger, cancels back to shown), other layers via `BackHandler`, first-launch permission request (READ_SMS, READ_CONTACTS; the real flow is OnboardingFlow in 3c), `enableOnBackInvokedCallback` in the manifest.
- Data: `InboxStore` (Room -> snapshot off the main thread), `SyncController` (migration, contacts, newest 200, live changes, saved years after 3 s, Show more), `PhotoRepository` (decoded cache, no flicker), `InstrumentStore` (account chips, indexed over ALL received bank messages like the old app), `ConversationActions`, `MessageSender` stub, new DAO queries (latest incoming, newest-N window, count, jump count, stats, bank texts).
- `ui/inbox/InboxScreen`: floating `PingTopBar` + `PingBottomTabs`, shared `EdgeEffect`, 3-pane swipe pager (25 % / 450 velocity thresholds, standard spring on commit, bouncy snap-back, soft slide-in after a tab tap, neighbours only while dragging), FAB (bouncy enter, hides on scroll, 24 -> 36 dp radius on press), history card, skeletons, top progress, empty states. Scroll distance is read through a nested-scroll connection (an index estimate would expand the bar when the tall Latest card leaves).
- `ui/chat/ChatFeed` (pure), `ChatController`, `ChatScreen`: reversed LazyColumn (opens at the bottom, older messages never move the view), groups within 5 min, day chips, thread start / Show earlier, 16 -> 80 -> +100 window, jump-to-message with flash, drafts, OTP copy, account chips, scheduled cards, overflow menu (E4) and details sheet (E5) with working quick actions, real dialer for phone threads, quick replies only for phone threads with an empty box, toast above the composer, tappable links.
- Tests added: back layers, nav state, badges, bar settings, scroll tracking, feed grouping / chips / windowing, Room queries, actions, inbox snapshot. Renders: `InboxScreenRenderTest` (7 PNGs).

Stand-ins (to be replaced, listed so nothing looks finished that is not):
- Long-press, search, new chat -> a short message ("arrives in 3b"). Profile photo -> **temporary test-settings sheet** (bar style, edge effect, theme, tabs) so glass can be tried on the real inbox; removed in 3b/3c.
- In the chat: link tap, schedule button, business picture editor -> messages; long-press on a bubble -> small stand-in sheet (Copy OTP, Copy text, Star, Delete with confirm); Report / Not spam -> message (Phase 5).
- Send says "Not available in the test build" in dev and keeps the text; "Send now" likewise. Real sending is Phase 4.
- "Show more" loads the newest unloaded year directly (HistorySheet is 3b).
- No spam filter yet: suspected spam shows in the lists until Phase 5. Starred folder view and the profile menu folders: 3b.
- Details sheet: SIM is a "SIM 1" / "SIM 2" capsule after Pinned (user decision 8 Nov), no row, no new permission (`SimLabels`: modem count + static `SubscriptionManager.getSlotIndex`; shown only on two-slot phones; NOT verified on a dual-SIM phone). Header avatar shows initials, not the photo.
- The Phase 1/2 throw-away screens are no longer reachable (MainActivity opens AppRoot); the files are still there until 3c.

Behaviour differences on purpose: the counter follows Settings > "Character & SMS Segment Counter" (the old chat ignored it); Mark-as-read clears Ping's badge but in dev the phone is not written, so the next sync brings the badge back.

Unknown / must be checked on the phone: pager feel and tab slide; FAB; glass and edge blur frame times on the real inbox (Phase 1 result was for the synthetic list); the chat opening at the bottom, the keyboard, jump-to-message position (`scrollToItem` offset in a reversed list is my reading of the docs); link taps vs long-press inside a bubble; predictive back feel; day-chip text from the phone's ICU; first-launch permission flow; photo avatars.

## 3b (9 Nov 2026): sheets, search, new chat, history, profile menu, folders

Done (compiles for dev and prod; all unit tests pass on each flavor, counts in the chat reply):
- `ui/sheets/ActionSheets.kt`: restyled conversation and message sheets (E7: 52 dp rows, 36 dp tonal circles, red / amber tonal for risky rows, confirm cards). Pure rules `ConversationSheetRules`, `MessageSheetRules`. `ConversationSheetHost` at the root of AppRoot (long-press in the inbox); the chat uses `MessageSheetContent`.
- `ui/sheets/LinkAndScheduleSheets.kt`: link sheet (`LinkSheetRules`) and schedule sheet (`SchedulePresets`; platform date and time dialogs). Deliberate fixes of two old bugs: the default date came from the UTC date, and after 11 pm the default time was the invalid "24:00".
- `ui/search/`: real field in `PingTopBar` (clear X, focus ring, `holdOpen`, expand-and-focus after 170 ms); `SearchRules` (chats by name / number / digits, messages by words and dates, snippets), `SearchResultsPane`, `rememberSearchUi` (off the main thread, keeps the previous results while computing). Message hit opens the chat on that message (`jumpTo`).
- `ui/newchat/`: `NewChatHost` + stateless `NewChatPanel`; `ConversationActions.startNew` (= `startNewConversation`; draft conversation with `threadId = null`, merged by the syncer); `SyncController.syncContacts`.
- `ui/sheets/HistorySheet.kt`: year list (Loaded / Loading / Load, staggered rise-in); `SyncController.refreshYearCounts`. Both "Show more" buttons (inbox card and search hint) open it, like the old app.
- `ui/profile/ProfileMenu.kt`: floating menu (w 288 dp, bouncy from the top right), counts (`ProfileMenuRules`), folder chip under the bar, `StarredPane`; folders go through `nav.selectTab`. "Mark all as read" calls `markConversationRead` for every unread conversation (Ping's badge clears; the phone is only written as default app).
- The render test caught a crash before the phone: negative padding on the camera badge (now an offset).

Findings: the old inbox long-press sheet has NO "Add to Paddhu" row (master prompt D1 says "where it applies"); only the message sheet has it (received messages). Not added to the conversation sheet.

Stand-ins still in place (3c unless noted): profile photo editor and business picture editor (toasts), Privacy Policy and Open source & credits (toasts), Settings from the menu opens the temporary test-settings sheet, "Add to Paddhu Pusthakam" (Phase 6), Report / Not spam (Phase 5), sending and "Send now" (Phase 4).

Unknown / must be checked on the phone: keyboard timing for search and New conversation; the contact picker and the permission request in "Sync Contacts"; the date and time dialogs inside the schedule sheet; sheet slide feel; menu position under the picture on a real phone; "29 Sept" vs "29 Sep" in result dates (same ICU question as Phase 2); that search covers messages of loaded years only (hint offers more).

## 3c (10 Nov 2026), first part: settings, info screens, picture editor, banner, tablet layout

Done (compiles for dev and prod; **246 unit tests pass on each flavor**, 0 failures):
- `ui/settings/`: `SettingsScreen` (every section of `SettingsModal.tsx`, same order and labels), `SettingsParts` (card, section header, switch, chips, slider, avatar, link cards), `ThemePicker`, `SettingsHost` (builds the state from the stores; slide-up panel on a phone, centred dialog from 768 dp), `SettingsRules` (date range, status line, which controls show, texts; tested). The temporary test-settings sheet is gone. Renders `settings-light.png`, `settings-dark-glass.png` compared with the screenshots: layout, colours, spacing match.
- `ui/info/`: `InfoPanel` frame, Logs, Credits, Privacy (`PolicyText` = text copied as is). `platform/AppLog` (last 600 lines, file-backed, plus the crash file), `NativeLogs` (exit reasons, logcat), `LogReport`. `PingApplication.onCreate` starts the log.
- `ui/photo/`: `PhotoCropMath` (geometry of `PhotoCropper`), `PhotoCodec` (source 1024 px, 256 px saved JPEG, white background), `PhotoEditorHost` (photo picker, crop dialog, saves PROFILE / PROFILE_SOURCE / BUSINESS). Wired to Settings, the profile menu, the chat overflow menu and the inbox long-press sheet.
- `ui/banner/`: `BannerState` (in `AppGraph.banner`) + `NotificationBannerHost` (8 s auto-dismiss, drag up to dismiss, Copy OTP, Mark as read). Nothing shows it yet: Phase 4's receive path must call `graph.banner.show(BannerItem(...))` when `headsUpBannerEnabled` and the app is open.
- `ui/tablet/`: side by side from 768 dp, list 360 / 400 / 420 / 460 dp from 768 / 1024 / 1280 / 1536 dp, empty pane, chat fades in. Tested: breakpoints.
- DAO `paddhuCandidates` + `SettingsRules.exportCount` give the "N transaction messages in this range" count (business senders, not phone numbers, `isTransactionSms`, loaded messages only, like before).

Findings:
1. **Possible bug from 3a/3b, fixed now:** in `AppRoot` the `BackLayer(...)` calls were placed ABOVE `CompositionLocalProvider(LocalBackLayers ...)`, so they would register on a different instance than the one `BackHandler` reads. They now sit inside the provider. Not verified on a phone: please test the system back gesture from the chat, search, a tab, Settings.
2. **Master prompt A4/Appendix D says "three-pane from 1280 dp". The old code has no third pane** (`useIsWide` exists in `motion.ts` but nothing uses it). Not built. Tell me if you want a sidebar as a NEW feature.
3. The privacy text says "Ping does not connect to the internet itself". Master prompt A6/A7 needs it changed once logos and model updates use the network (Phase 6/7); the wording depends on decisions not made yet, so it is unchanged.
4. In `dev`, "Read & Send SMS" in Settings only checks read access (dev has no send permission).
5. "Sync Device SMS & Contacts" shows no counts in its message (the new sync does not report them).
6. Date fields use a pill with a chevron at 16 sp, taken from the screenshots (the old code was a plain `<input type="date">`).

Not done in 3c: **OnboardingFlow** (765 lines, steps welcome / privacy / theme / restricted settings / SMS / notifications / contacts / summary; needs the Phase 4 default-role and permission flows), removal of the throw-away `ui/phase1/` screens (best done together with onboarding), a render of the picture dialog and the banner, `docs` for the tablet empty pane render.

Unknown / must be checked on the phone: Settings glass / blur / slider feel, date picker dialog, permission request flow, picture picker + crop gestures (one finger moves, two zoom), banner drag, tablet layout, system back (finding 1), the log screens' real crash / exit / logcat output, last-sent time format in other locales.

## 3c (10 Nov 2026), second part: onboarding, throw-away screens removed

Done (compiles for dev and prod; **273 unit tests pass on each flavor**, 0 failures; 27 new):
- `ui/onboarding/`: `OnboardingRules` (steps, skip, back, direction, canAsk / needsSettings, summary rows, texts, launch and finish decisions; tested), `OnboardingParts` (drifting blobs, icon tile with pulse ring / logo corner / check badge, buttons, chip, step layout), `OnboardingScreen` (stateless `OnboardingContent`: top row with back / dots / skip, steps slide with "wait" mode 0.26 s), `OnboardingHost` (permission requests, re-read on resume, privacy accept, links switch, theme, restricted-settings flag, finish).
- `platform/SetupPermissions`: port of `buildSetupStatus` / `isPermissionBlocked` (`SetupRules`, tested). Which groups were asked comes from `PingFlags.askedGroups`. In `dev` the "SMS" group is read access only (no SEND/RECEIVE declared).
- `AppRoot`: the old first-launch permission dialog is gone. The setup opens when the stores are read, the old-app import has run (new `AppGraph.migrateOldAppData` is serialised with a mutex, so a returning user with the imported `setupDone` flag never sees it) and `setupDone` is false. Settings > Setup guide reopens it.
- `ui/phase1/` deleted. `FrameStats` moved to `util/` (its test is kept). `PingText` got a `textAlign` parameter.
- Renders: `build/renders/onboarding-*.png` (11, light and dark). Viewed: welcome, privacy, blocked SMS (dark), summary with missing items.

Findings:
1. Old copy kept as is, but wrong today: the privacy step says links can be changed "under SMS & Messaging", and Settings has no section of that name (it is "Standard text & carrier preferences"). Not changed (pixel-faithful); say if you want the sentence fixed.
2. After the last step the old app also called `checkDefaultSmsApp()`. That arrives with the default-SMS role in Phase 4.
3. The blobs use a radial gradient that matches a 64 px CSS blur instead of a blur pass (no per-frame blur cost). Compared by eye only.
4. Tailwind colours of the chips use the same hex values as the Settings chips (v3 style), for consistency.

Not done in 3c: render of the picture dialog and of the banner; the tablet empty-pane render.

Unknown / must be checked on the phone: setup on a fresh `dev` install (the whole flow, system permission dialogs, "Open App Info" and back, auto-advance 900 ms after a grant, "Decline and leave Ping" moving the app to the background), back gesture in the setup (previous step; on the welcome step the app goes to the background), blobs and pulse ring smoothness, reopening from Settings > Setup guide, that "Allow restricted settings" step is shown (Android 13+ always true on minSdk 33).
