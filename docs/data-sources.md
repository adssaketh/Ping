# Data sources of the old Ping and where each goes (master prompt A8)

Found by reading `src/` and `android/` (no IndexedDB, no files). All old data stays untouched by this release (safety net).
The importer is `data/migration/LegacyImporter.kt`; `LegacyKeys.kt` lists the keys; `MigrationTest` covers every row below.

## WebView localStorage, origin `https://localhost` (capacitor.config.json: androidScheme https)
| Key | Content | New home | Notes |
|---|---|---|---|
| `gm_sms_conversations_v2` | conversations: pin, archive, block, unread, draft, category, last message, SIM | Room `conversation` | ids kept (`conv-dev-<thread>`, `conv-<ms>`); `avatarColor` dropped (derived from the name) |
| `gm_sms_messages_v2` | newest 1,500 phone messages + every Ping-only (scheduled / sending / failed / unsent) + starred | Room `message` | `m-dev-<smsId>` -> `smsId`; a message whose conversation is missing is skipped and counted |
| `gm_sms_contacts_v2` | contacts | Room `contact` | phone contacts are re-read at the next sync; `contact-web-*` (added by hand) are kept |
| `gm_sms_settings_v2` | all settings | DataStore + tables | `profilePhoto`, `profilePhotoSource` -> `picture`; `loadedYears` -> `loaded_year`; `spamAllow/Block` -> `spam_sender`; `spamLearned` -> `spam_learned`; unknown values fall back to defaults, `glassOpacity` clamped 0-100 |
| `gm_sms_contact_photos_v1` | contact photos (data URLs) | Room `picture` (CONTACT) | decoded to bytes |
| `gm_sms_business_photos_v1` | pictures chosen for businesses | Room `picture` (BUSINESS) | an undecodable one is skipped and counted |
| `ping_setup_done_v1`, `ping_restricted_ack_v1` | onboarding flags | DataStore flags | |
| `ping_applog_v1` | in-app log | **not migrated** | rebuilt from scratch |

## SharedPreferences
| File | Content | New home |
|---|---|---|
| `ping_paddhu` | `autoSend`, `lastSentAt`, `lastError`, `outbox` (set of one-message JSON) | DataStore (`paddhuAutoSend` wins over the web copy), flags, Room `paddhu_outbox` (JSON kept byte for byte) |
| `ping_setup` | `asked_sms/contacts/notifications` | DataStore flags (tells "never asked" from "blocked") |
| `ping_spam` | mirror of the spam settings for the receiver | not migrated (same source: settings) |
| `ping_ui` | `bar_bg` splash colour cache | not migrated (recomputed) |

## Stays where it is
SMS and MMS content: the system provider (re-read; Room only mirrors it).

## Rules
Parse everything first (an unreadable present key aborts, nothing written) -> one Room transaction with verification (mismatch rolls back) -> DataStore -> mark done last. Rows that exist are never overwritten, so a repeat is harmless. Fresh install or `dev` build: nothing to migrate, not marked done.

## Proven how
JVM: `MigrationTest` (synthetic data in the old shapes). Emulator: `.github/workflows/native-migration.yml` installs the old app, seeds it through DevTools (`tools/migration/seed-old-app.mjs`), installs the new `prod` APK over it, `MigrationEmulatorTest` imports and compares. **Written, never run.** Phone: Phase 7.
