# Switch-over and regression checklist (Phase 7, run on the owner's phone)

Tick each line. Anything that fails: STOP, note the exact text on screen, send it back. Do not uninstall anything to "try again":
after the prod install the old Ping's data is still stored on the phone (safety net), but Android cannot go back to the old version.

## 0. Before touching anything
- [ ] SMS backup made with the CURRENT Ping and copied somewhere safe (not only on the phone).
- [ ] Write down, from the CURRENT Ping, these numbers: unread count per tab; Archived, Starred, Spam, Blocked counts (profile menu); Settings > "Learned from your taps"; the numbers in brackets in SMS Backup & Data; Blocked Numbers count; whether "Send new bank messages automatically" is on and its "Last message sent" time; the theme, bar style and glass settings you use.
- [ ] Note 3 conversations you pinned and 1 you archived, and 1 draft or scheduled message if you have one.
- [ ] CI is green on the commit you are installing: Build native Ping (Kotlin), Native migration test, Native messaging test, Native release smoke test.

## 1. Update Paddhu Pusthakam first
- [ ] Install the updated Paddhu (branch `ping-native-integration`) over the installed one. Your data is still there.
- [ ] With the CURRENT Ping, tap "Add to Paddhu" on a bank message: it must arrive in Paddhu. If Paddhu says "caller not allowed", STOP (the pinned signing digest does not match your installed Ping; the fix is adding a second digest).

## 2. Install the new Ping over the old one
- [ ] Install `ping-native-prod-release-apk` (NOT dev) over Ping. Android says "Update", not "Install", and the app keeps its name and icon.
- [ ] Open it. It may take a few seconds the first time (migration). If it asks to be the default SMS app, accept.
- [ ] Settings > Default SMS App shows "Active Default", and all three permission chips are ticked.

## 3. Nothing lost (compare with section 0)
- [ ] Unread counts per tab, Archived / Starred / Spam / Blocked counts match (a few spam differences are possible: the new filter re-scores).
- [ ] The same conversations are pinned and archived. The draft and the scheduled message are still there.
- [ ] Theme, bar style, glass settings, profile name and picture are kept. Business pictures you set are kept and still win over logos.
- [ ] "Learned from your taps" is the same number. Blocked numbers are the same.
- [ ] Settings > Logs shows the migration entry with no errors.

## 4. Receiving and sending
- [ ] Ask a friend to text you (or use a bank OTP): the notification appears at once with the sound / banner you set. Tap it: it opens that chat.
- [ ] OTP message: the "Copy OTP" button on the notification copies the code.
- [ ] Two messages from the same sender are grouped in the notification shade.
- [ ] Send a text to a friend: clock, then sent, then delivered ticks. The counter shows characters and SMS parts.
- [ ] Reply from the notification (if shown) and schedule a message for 2 minutes ahead: it sends on time with the screen off.
- [ ] Dual SIM: an incoming text on SIM 2 is answered from SIM 2.
- [ ] Respond-via-message: reject a call with a message (from the call screen).

## 5. Screens and feel
- [ ] Inbox: tabs, latest card, FAB, "Show more" (one year loads), search (people, text, a date).
- [ ] Chat (redesign): header, day separators, bubbles, tap a bubble for its time, star, copy, delete, long-press sheet, links open the link sheet, OTP panel, details sheet, call button (phone-number chats open the dialer).
- [ ] Bottom bar: shrinks while you scroll down, grows the moment you scroll up, the pill stretches between tabs. Top bar collapses and expands.
- [ ] Glass on: scrolling stays smooth. Switch to Solid and back.
- [ ] Light, dark and system theme; Material You colours follow the wallpaper.
- [ ] Spam: a known spam text goes to Spam without a loud notification; "Not spam" and "Report spam" work; Reset learning works.
- [ ] Backup: Back up SMS writes a file. Restore SMS (only on a spare file or after deleting one test message) adds messages back without duplicating.
- [ ] Logos: bank and brand chats show logos; airplane mode keeps the bundled ones; Settings > Clear logo cache works; "Fetch business logos" off removes online ones.

## 6. Paddhu Pusthakam (all with the NEW Ping and the UPDATED Paddhu)
- [ ] Single message: long-press a bank message > Add to Paddhu: opens Paddhu with the message. Same from the notification button.
- [ ] Auto-send: switch it on, receive a bank text with Paddhu CLOSED: Settings shows "Last message sent" updated; open Paddhu: it is in the review list or saved. The status line is right.
- [ ] Paddhu not installed case is only for a spare phone: skip on the real phone.
- [ ] Date range: Settings > Send to Paddhu: pick this month, share to Paddhu, import: counts match "N transaction messages in this range".
- [ ] DUPLICATES: send the SAME bank message by the notification button, then by auto-send, then in a date range: Paddhu shows it ONCE.
- [ ] Reboot the phone with Paddhu closed and a bank text received just before: after reboot the message still reaches Paddhu.
- [ ] Logos show in Paddhu's review list and on the transaction.
- [ ] In Paddhu, a transaction made from a Ping text has "View SMS in Ping": it opens that message, scrolled and flashed. For a message you deleted it fails safely (no crash).
- [ ] Fixed deposits: only after this passes, the developer flips `INCLUDE_FIXED_DEPOSITS` to true.

## 7. Finish
- [ ] Uninstall Ping Dev.
- [ ] Keep the SMS backup file for at least a month.
- [ ] Tell the developer: speed compared with the old Ping (cold start from a notification, inbox scroll, chat open).
