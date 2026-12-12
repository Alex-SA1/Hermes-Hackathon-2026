# Data model

## Server: identity, devices, opaque relay

Flyway owns PostgreSQL. V1 creates internal users, external Google identities, challenges, and revocable opaque sessions. V2 adds registered devices. V3 and V4 once added readable wellbeing records and a change stream. V5 adds Chrome pairing, V6 adds encrypted delivery, V7 removes the readable wellbeing and change tables, and V8 adds database-level relay ownership constraints. V7 refuses to run if legacy readable wellbeing rows remain, so another installation must reconcile those rows with Android first. The live schema has no server-side `PatternEvent`, journal, check-in, settings, or app-class table.

| Table | Purpose |
|---|---|
| `app_users` | Stable internal user ID and display name, independent of Google. |
| `external_identities` | Provider and provider subject linked to an internal user. |
| `auth_challenges`, `auth_sessions` | Short-lived Google nonce challenges and hashed, revocable, device-bound bearer sessions. |
| `registered_devices` | Stable server device ID, user and installation IDs, platform, type, name, timestamps, and soft removal. |
| `device_push_tokens` | One FCM token per active Android device for content-free wake-up signals. |
| `chrome_pairings` | Pending Android approval, request-token hash, browser public key, and encrypted relay-key handoff. |
| `relay_streams` | Serialized sequence and acknowledged cursor per recipient device. |
| `relay_receipts` | Message UUID, owner, sender, target, sequence, and ciphertext hash for retry deduplication. |
| `relay_messages` | Queued nonce and ciphertext for one recipient. Deleted on acknowledgment. |

The relay checks both sender and recipient ownership. It cannot decrypt or classify payloads. The browser's public key and encrypted key handoff are visible to the server, so the phone and browser compare the public-key fingerprint out of band during approval. See [SYNC.md](SYNC.md).

## Android: readable source of truth

Room uses one file per account, `clementine-<user id>.db`, and a separate demo file. Files are excluded from cloud backup and device transfer. Sign-out keeps local history. Database version 5 adds a durable decrypted relay inbox and cursor; the server's receipt is acknowledged only after the Room transaction commits.

| Table | Purpose |
|---|---|
| `apps`, `app_classes` | Android packages or browser sites and user-overridable risk classes. IDs use `<platform>:<package or site>`. |
| `pattern_events` | Immutable detected moments: app, pattern code, time, internal severity, rule version, and short evidence. |
| `app_sessions` | Locally observed app visits used for detection and trends. |
| `check_ins`, `journal_entries` | Private reflection on the device. |
| `user_settings` | Bedtime, work schedule, and personal goal. |
| `progress_actions`, `swap_completions` | Explicit urges resisted and completed alternative activities. |
| `relay_inbox`, `relay_cursor` | Decrypted incoming payloads and the last locally committed relay sequence. |

`AppContainer.accountData(userId)` is the write path for real behavior. `visibleData(userId)` switches screens to the separate sample database while demo mode is enabled. Repositories own Room access; screens and detectors do not use server persistence entities. Dashboard, badges, detection, friction, and report features read local records. The badge system uses accomplishments and observations, without XP.

Chrome `PATTERN_EVENT` payloads arrive through `relay_inbox`. Android validates the site and event, maps the site to a `CHROME_EXTENSION` app, and inserts the event by its stable ID. A user's Android `SAFE` class override suppresses imported events for that site. This importer adds no new Room table or migration.

Raise `ClementineDatabase.version` and commit the generated schema file when changing Room. Existing account files must migrate without erasing history.

The popup's `DASHBOARD_SNAPSHOT` is a derived view of Android Room data. It is encrypted in transit and cached in Chrome extension storage alongside the recipient's encrypted inbox and cursor. It adds no PostgreSQL or Room table; the server sees only a relay envelope.

The full badge catalogue is part of that derived snapshot, not another database table. Android sends each badge's stable ID, display text, target, count, and unlock time; Chrome renders the catalogue and detail page without recalculating achievements.

Chrome quick choices become Android `progress_actions` rows after validation. The action UUID is the Room primary key, so a retried encrypted message cannot duplicate an urge or swap. Chrome keeps a small local status list until the phone's encrypted confirmation arrives. The relay and PostgreSQL do not gain any readable action columns.
