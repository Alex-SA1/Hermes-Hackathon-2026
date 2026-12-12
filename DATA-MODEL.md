# Wellbeing foundation data model

> **Moving to local-first.** This page describes what V1-V4 implement today. Under the local-first architecture in [ARCHITECTURE.md](ARCHITECTURE.md), apps, classes, pattern events, check-ins, journal entries, and settings move to Room on the phone. The server keeps only users, identities, sessions, devices, push tokens, and an encrypted relay queue.

Flyway migrations own the PostgreSQL schema. V1 defines internal users, external login identities, challenges, and sessions. V2 defines registered devices. V3 adds the wellbeing foundation records below. V4 adds sync streams, changes, and device push tokens. Spring Data JPA maps these tables, and Hibernate validates mappings without creating or changing tables. Event upload and sync are implemented; detection, settings, journal, check-in, and reporting APIs remain separate features.

| Record | Purpose and ownership |
|---|---|
| `user_apps` | A user-scoped application or site identity. `platform` distinguishes Android packages from Chrome site identifiers. `(user_id, platform, external_app_id)` prevents duplicate app records for that user. Site identifiers should be normalized origins or domains, without URL paths, queries, or page content. Archiving preserves historical event references. |
| `app_classes` | One classification per user app. `risk_level` is `HIGH`, `MEDIUM`, or `SAFE`; `category_code` is a separate extensible label such as `WORK` or `MONEY`. `source` records whether the classification is a default or a user's choice. A user override does not change anyone else's classification. |
| `pattern_events` | Immutable detected events with a client-generated UUID for retry deduplication, primary app, device, pattern code, occurrence time, internal severity 1–3, rule version, and structured evidence. Evidence is for minimal explanatory facts such as counts and durations; it must not contain page content or private journal text. The severity is internal and must not be presented as a percentage. |
| `pattern_event_apps` | Optional additional apps and their roles (`RELATED`, `SOURCE`, `TARGET`) for app switching and substitution patterns. The primary app remains on `pattern_events`. |
| `check_ins` | Answers to intention, context, or mood prompts. A check-in may link to a pattern event, and can exist independently for periodic wellbeing prompts. Private by default. A deletion tombstone can clear answer fields while retaining its ID for a later sync change. |
| `journal_entries` | User-dated reflections, private by default. Multiple entries per day are allowed. A deletion tombstone clears title and body, preserving the ID for a later sync change. Private entries must be excluded from therapist reports. |
| `user_settings` | One row per user for an IANA time zone, optional bedtime, and optional fixed work hours plus selected weekdays. `work_days_mask` uses Monday bit 1 through Sunday bit 64; the work fields are either all set or all absent. The time zone is needed to interpret local times and journal dates. |

All feature records refer to stable internal user UUIDs, never Google subjects or email addresses. Composite foreign keys on `(user_id, referenced_id)` prevent a pattern event, related app, check-in, or journal entry from pointing at another user's device, app, or event. Database constraints protect these ownership relationships even if a future API has a bug. Future controllers must still scope reads and writes to the authenticated user.

The schema keeps app risk separate from event severity. A high-risk app alone does not mean use was compulsive; the detector must evaluate context and personal baseline. Pattern codes and category codes are strings so new evidence-backed rules can be added without changing a PostgreSQL enum. Rule versions preserve the meaning of historical events when detection logic changes.

V4's `sync_streams` serializes each user's change sequence; `sync_changes` stores resource type, ID, operation, and sequence without copying resource content; `device_push_tokens` links one FCM token to an active Android device. Event upload, change cursors, and WebSocket/FCM signals use these records. Usage-duration aggregation and the wider UI remain planned. See [SYNC.md](SYNC.md). Private text is currently stored in PostgreSQL for future user-controlled sync; it is not end-to-end encrypted. Do not claim on-device-only storage or include private entries in exports without an explicit user decision.

## On the phone (Room)

Room is the source of truth. Each account has its own database file, `clementine-<user id>.db`, so people sharing a phone never see each other's data. Signing out keeps the file, because it is the only copy. The files are excluded from cloud backup and device transfer. They are protected by Android's app sandbox and device encryption; the app does not add its own encryption to them.

| Table | Package | What differs from the server table |
|---|---|---|
| `apps` | `apps` | The ID is `<platform>:<package or site>`, so the phone and the extension agree on it without asking each other. |
| `app_classes` | `apps` | A user's choice is never overwritten by a default. |
| `pattern_events` | `patterns` | No device ID. Events never change: recording the same ID twice keeps the first. Related apps are not stored: an app-switching event names the app opened most, and its evidence counts the apps. |
| `app_sessions` | `detection` | Phone only. One row per visit to an app: which app, start and end. Kept for 15 days. See [DETECTION.md](DETECTION.md). |
| `progress_actions` | `dashboard` | Explicit resisted urges and completed alternative activities, optionally linked to a pattern event. |
| `check_ins`, `journal_entries` | `reflection` | Private by default. Deleting removes the row; there are no tombstones. |
| `user_settings` | `settings` | One row. No time zone: the phone knows its own. Work start, end and days are set together or not at all. |

Features use the repository interfaces (`AppRepository`, `PatternEventRepository`, `CheckInRepository`, `JournalRepository`, `SettingsRepository`, `AppSessionRepository`, `ProgressActionRepository`), reached through `AppContainer`:

- **Screens read** `visibleData(userId)`. It switches to the sample data while demo mode is on.
- **Detection and anything else recording real behavior writes** to `accountData(userId)`, even in demo mode.

Demo mode (Settings → Demo mode) keeps its made-up two weeks in its own file, `clementine-demo.db`, and refills it each time it is turned on. Its events have rule version `demo`.

To change a table, raise the version in `ClementineDatabase`, add a migration (Room can write it itself when a table or column is only added), and commit the new file in `android-client/app/schemas/`. Never use a destructive migration: it would erase the user's history.

## Dashboard and badges on the phone

Room version 4 adds `progress_actions` for explicit `URGE_RESISTED` and `HABIT_SWAP` records. An action can optionally refer to a detected pattern; only completed swaps have an activity name and positive duration. This lets future friction and swap features record outcomes without changing `PatternEvent`, which remains an immutable observation. The dashboard reads pattern events, check-ins, actions, and the user's goal from their visible account data. Demo mode writes sample actions only to its separate database.

`user_settings` also holds an optional goal activity and minutes per session. The "time reclaimed" card counts minutes in completed alternative activities logged during the last seven days; it does not estimate unobserved screen time. Goal equivalents divide those minutes by the chosen session length. Urges resisted and swaps are explicit action counts. The two-week pattern trend and peak hours count detected events. A separate high-risk app trend sums local `app_sessions` durations for apps currently classified `HIGH`; it shows recorded time, not an inferred reduction. Daily and weekly records name the most recorded actions or patterns and never interpret a day with no events as a proven calm day. Badge unlocks are derived from local history; reflection badges identify patterns without awarding points or XP.
