# Phase 3 handoff: screens (in progress, split into 3a / 3b / 3c)

Split agreed with the user (8 Nov 2026): 3a = app shell, back stack, inbox, chat view (+ unported helpers); 3b = search, new chat, action sheets,
link/schedule sheets, profile menu; 3c = settings, theme picker, photo editor, business pictures, logs, credits, privacy, onboarding,
notification banner, tablet panes, removal of the Phase 1/2 throw-away screens.

## 3a so far
- Ported with golden vectors from the old TypeScript: `Instrument` (+ generated `KnownAccountsData`, the user's own account names, repo must stay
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
  credit stay. `KnownAccountsData.kt` (real account names) is allowed because the repo is private; never make the repo public without removing it.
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
