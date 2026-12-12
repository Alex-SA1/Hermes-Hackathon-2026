# ClemenTime: how the system works

This is a guide to the **code currently on this branch**, not a promise that every part of the product plan is finished. Start with the short overview; the later sections explain each path in more detail.

## The two-minute picture

ClemenTime has three projects:

| Part | What it does today | Main tools |
| --- | --- | --- |
| **Android app** | Signs in, registers and manages devices, observes phone usage, detects patterns, shows the dashboard, badges, swaps, check-ins, journal, settings and demo mode. It keeps these readable wellbeing records on the phone. | Kotlin, Jetpack Compose, Material 3, ViewModel, Coroutines/Flow, Room, WorkManager |
| **Backend** | Verifies Google sign-in, issues revocable sessions, manages device records, accepts pattern-event uploads, serves a change cursor, and sends change signals. | Java 21, Spring Boot, Spring Security, Spring Data JPA, Flyway |
| **PostgreSQL** | Holds the backend's users, identities, sessions, devices, push tokens, app/event records, and change log. | PostgreSQL 17 in Docker Compose for local development |
| **Chrome extension** | Currently a WXT/React starter popup and example background/content scripts. It does not yet authenticate, monitor browsing, or sync with the phone. | WXT, TypeScript, React |

**The central distinction:** the phone's Room database powers the wellbeing screens. PostgreSQL powers server authentication, device management and the *current* server sync API. These are separate databases. The current sync code does **not** make them one shared source of truth: the detector writes Room, but does not queue those events for upload; downloaded server resources go into a separate Android `sync.db`, not into Room. The intended encrypted relay described in [ARCHITECTURE.md](ARCHITECTURE.md) is not implemented yet.

```mermaid
flowchart LR
  Usage[Android usage events] --> Detector[On-phone detector]
  Detector --> Room[(Room: per-account wellbeing data)]
  Room --> UI[Compose screens and local notifications]
  Android[Android auth, devices, sync client] <-->|HTTPS and WebSocket| API[Spring Boot API]
  API --> PG[(PostgreSQL: account, devices, current sync data)]
  API --> FCM[FCM change signal]
  FCM --> Android
  Android --> SyncDB[(Android sync.db: outbox, inbox, cursor)]
  Extension[WXT extension starter] -. no integration yet .-> API
```

## How the code is organized

### Android

`MainActivity` chooses between the welcome screen and the signed-in navigation. `ClementineApplication` creates the hand-written `AppContainer`. The container opens one Room file per user (`clementine-<user-id>.db`) and exposes the repositories for that account through `AccountData`. Each feature has its own package, such as `detection`, `patterns`, `dashboard`, `reflection`, `settings`, `auth`, `device` and `sync`.

The usual path is **Compose screen → ViewModel/state → repository → Room DAO → SQLite**. Room `Flow`s emit changes, so observing screens update automatically. Some smaller screens, notably Journal and Swaps, collect their repositories and save from a composable coroutine directly; that is how the current code works. `SessionViewModel` owns sign-in, device actions and sync startup. `DashboardViewModel` combines local repository flows into a screen state; the calculations in `DashboardSummary.kt` are plain Kotlin.

`AppContainer.accountData(userId)` is the real account database. `visibleData(userId)` returns the demo database while demo mode is enabled, otherwise the real one. Detection always writes to the real database. Room migrations are versioned and exported in `android-client/app/schemas/`; the current schema is **version 4**, with automatic migrations from versions 1, 2 and 3. Signing out clears the session but keeps the account database, because it may be the only copy of that history.

### Backend

Backend packages are grouped by feature under `backend/src/main/java/system/backend/`: `auth`, `devices`, `apps`, `patterns`, `sync`, plus persistence mappings for `reflection` and `settings`. Within a feature, `api` handles HTTP and DTOs, `application` runs the use case and transaction, `domain` contains feature concepts where needed, and `persistence/entity` and `persistence/repository` map and query PostgreSQL. A typical call is **controller → application service → Spring Data JPA repository → PostgreSQL**. Controllers return DTOs, not JPA entities. Spring Security checks bearer sessions before protected routes.

Flyway SQL files under `backend/src/main/resources/db/migration/` create and update the database. Hibernate uses `ddl-auto: validate`: it checks the mappings but does not create tables. Docker Compose starts **PostgreSQL only**; the Spring application must be started separately.

### Chrome extension

`chrome-extension/entrypoints/` contains the WXT popup, background script and example content script. WXT builds the browser manifest and React popup. The popup is still a starter counter. There is no ClemenTime browser activity pipeline or Android/backend connection yet.

## Walk through the important flows

### 1. Registration, login and session restore

1. Android asks `POST /api/v1/auth/google/challenges` for a short-lived, single-use nonce.
2. Android Credential Manager opens Google's account chooser and obtains an ID token for the configured **Web OAuth client ID**, including that nonce.
3. Android sends the token, nonce and an installation device descriptor to `/api/v1/auth/google` (registration) or `/api/v1/auth/google/login` (existing account only).
4. The backend verifies the Google token and nonce. It finds or creates an internal `app_users` row, keeps the Google subject separately in `external_identities`, registers the device, and returns a random **opaque bearer token**. This is not a JWT. PostgreSQL stores only the token's SHA-256 digest; the session expires after 30 days and can be revoked.
5. Android encrypts the token with an Android Keystore AES key before saving it in private preferences. On restart it opens the saved user's local screens immediately, then checks `/api/v1/users/me` in the background. A rejected session signs out; a network failure lets the local app remain open.

Registration can create an account; login cannot. Email is profile information, not the identity key. The backend uses its stable internal user ID to relate records, so another identity provider can be added later. `DELETE /api/v1/auth/sessions/current` revokes the current session.

### 2. Device management

Android creates a random **installation ID** once and keeps it in private preferences. It sends `ANDROID`, phone/tablet type and a display name. The backend assigns a separate device ID and enforces uniqueness per user and installation. Sign-in refreshes an existing installation rather than adding duplicates. Account and devices in the app uses `GET /api/v1/devices`, `PUT /api/v1/devices/current` when binding an older session, and `DELETE /api/v1/devices/{id}`. Removal soft deletes the device and revokes its sessions; removing the current device signs this app out. The extension could register as `CHROME_EXTENSION` later, but it does not do so today.

### 3. Usage detection and local nudges

After the user grants Android **Usage Access**, `UsageCollectorService` runs as a foreground service with an ongoing notification. While the screen is active, it checks usage about every 15 seconds. Android usage events become app visits in Room `app_sessions`; app metadata and risk classes live in `apps` and `app_classes`. Sessions are kept for 15 days.

Plain Kotlin rules examine visits, recent events and settings, then insert immutable `PatternEvent`s into Room. The current rules cover check-and-close, long scrolling, first feed check after waking, late-night use, rapid app switching, work after hours and money apps. Episodes have stable IDs so repeated scans do not duplicate them. Bedtime, work hours and risk classes affect the relevant rules. See [DETECTION.md](DETECTION.md) for exact thresholds and exclusions. Messaging and app substitution detection are not built.

`PatternNudges` watches new local pattern rows while the signed-in `MainActivity` is observing and posts a friendly Android notification if notification permission is available. The foreground detector itself does not directly post these nudges, so delivery while the activity is absent needs further integration. No network request is needed for detection or the dashboard.

### 4. Today, dashboard and badges

The Today screen reads `DashboardViewModel`, which combines local pattern events, explicit progress actions, check-ins, app visits, app classes and user settings. It shows a **14-day event trend**, peak event hours, the current and previous weeks, high-risk app usage trends, and daily/weekly records. These are counts of recorded facts, not a diagnosis or proof that a quiet day was good.

The user can log an urge they resisted or a **timed alternative activity**. Both are saved as `progress_actions`. “Time reclaimed” is the sum of *logged alternative activity minutes in the last seven days*; it is not automatically inferred from screen time. The user can set a goal activity and minutes per session, such as guitar for 20 minutes. The app divides logged minutes by that session length to show a goal equivalent.

Badges are **derived from local history**, with no badge table and no XP. The catalogue includes helpful action badges (for example **A New Route**, **Swap Gardener**, **A Quiet No**) and reflection badges (for example **Loop Spotter**, **The Night Light**). A badge unlocks when its recorded action, check-in or pattern count reaches its target; the detail screen explains it and shows the earned time. The Boomerang requires a resisted-urge action linked to a check-and-close event, so it is not awarded simply because a loop was detected.

### 5. Swaps, check-ins, journal and settings

The Swaps tab has **quick swaps** (Stretch, Drink water, Walk). Tapping one adds a `swap_completions` row; the most-completed choice becomes the suggestion. These quick taps have no duration and **do not** add reclaimed minutes or timed-activity badges. The same tab also shows timed activities logged from Today, which do count toward those metrics.

The Journal tab saves a check-in with context (alone, friends, work or hobby) and mood, and shows past answers. It also lets the user create or edit today's journal entry, private by default. These records are in Room. The private flag is stored, but there is currently no report export pipeline to apply it to. Settings lets the user choose bedtime, work hours and days, and change app risk classes. The detector reads those settings on its next collection pass; changing a risk class does not rewrite past events.

### 6. Demo mode

Settings → Demo mode fills a separate `clementine-demo.db` with two weeks of sample apps, events, sessions, actions, check-ins, journal entries and settings. The trigger buttons insert a fresh sample pattern. Signed-in screens read this database through `visibleData` while demo mode is on, but real detection continues writing to the real account file. Turning demo mode on starts the sample database fresh; turning it off reveals real data again. Debug builds also support a `testAccount` launch argument for automated UI flows without Google sign-in.

## Android ↔ backend ↔ database: what crosses the boundary

| Data or action | Android storage | Backend / PostgreSQL storage | Connection |
| --- | --- | --- | --- |
| Google account and session | Encrypted token and cached user in private preferences | Internal user, separate Google identity, hashed challenge and hashed session | Challenge and token exchange over REST |
| Device list and FCM token | Installation ID in private preferences | Registered devices and push tokens | Authenticated REST; FCM signals |
| Detected visits, classes, check-ins, journal, settings, timed activities, badges | Room per account; badges calculated from records | Server V3 has separate wellbeing tables, but most have no current product API | No automatic Room-to-server transfer for these records |
| Events submitted through the separate sync outbox | `sync.db` outbox/inbox and cursor | Readable `user_apps`, `pattern_events`, `sync_changes` | REST upload/catch-up; WebSocket/FCM wake-up |

The existing sync path works like this: `PatternEventOutbox.enqueue(...)` can put a JSON event with a client UUID in Android `sync.db`. `SyncWorker` retries uploads to `POST /api/v1/pattern-events`. The backend validates ownership and content, stores the app and event in PostgreSQL, and records an ordered change in the **same database transaction**. An identical UUID retry is accepted without creating a second event; conflicting content gets `409`. After commit it sends a small cursor hint through `/ws` (STOMP) and, when configured, FCM. Android then calls `GET /api/v1/sync/changes?after=<cursor>`, fetches supported resources by ID, and stores the page and new cursor atomically in `sync.db`. WorkManager also retries on a schedule, so missed signals are recoverable.

**Important current limits:** `UsageCollector` saves patterns to Room but never calls `PatternEventOutbox`; the outbox is an available integration point, not the detector's active path. `SyncWorker` stores fetched resources in `sync.db` and does not merge them into the Room tables used by Today, Journal or Badges. Server event rows are **readable**, and PostgreSQL V3 also contains tables for check-ins, journal and settings. There is no end-to-end encryption, device key exchange or encrypted relay queue. The Chrome extension has no sync client. Do not treat the current server as unable to read uploaded events or as a backup of all phone history.

## The databases at a glance

| Database | Key tables | Owner and purpose |
| --- | --- | --- |
| Android `clementine-<user-id>.db` (Room v4) | `apps`, `app_classes`, `pattern_events`, `app_sessions`, `progress_actions`, `swap_completions`, `check_ins`, `journal_entries`, `user_settings` | Each signed-in account's readable wellbeing history and screen state. No destructive migration. |
| Android `clementine-demo.db` (Room v4) | Same tables | Isolated sample history for demos. |
| Android `sync.db` (SQLite) | `outbox`, `changes`, `resources`, `cursors` | Account-scoped network retry and change-cursor state; currently separate from Room. |
| PostgreSQL (Flyway V1–V4) | V1: `app_users`, `external_identities`, `auth_challenges`, `auth_sessions`; V2: `registered_devices`; V3: apps, classes, pattern events, related apps, check-ins, journal, settings; V4: `sync_streams`, `sync_changes`, `device_push_tokens` | Backend identity, devices and current readable sync contract. User and device foreign keys protect ownership; JPA repositories access these tables. |

Android Room files are isolated by account and excluded from Android backup/device transfer; the app relies on Android's app sandbox and device encryption, not an extra Room encryption layer. Signing out does not erase the file. The server verifies ownership from the bearer session rather than trusting a user ID in the request.

## Where to look next

| Question | Start here |
| --- | --- |
| How does Android start and navigate? | `android-client/app/src/main/java/com/example/android_client/MainActivity.kt`, `core/navigation/MainNavigation.kt`, `core/AppContainer.kt` |
| How do registration and devices work? | `auth/SessionViewModel.kt`, `device/DeviceApi.kt`; backend `auth/` and `devices/`; [REGISTER.md](REGISTER.md), [DEVICES.md](DEVICES.md) |
| How are patterns found? | `detection/UsageCollector.kt`, `detection/rules/`, `patterns/`; [DETECTION.md](DETECTION.md) |
| How are the dashboard and badges calculated? | `dashboard/DashboardSummary.kt`, `dashboard/DashboardViewModel.kt`, `today/TodayScreen.kt`, `badges/BadgesScreen.kt` |
| How does current sync work? | Android `sync/`; backend `patterns/`, `sync/`; [SYNC.md](SYNC.md) |
| What is the intended future design? | [ARCHITECTURE.md](ARCHITECTURE.md), [master-prompt.md](master-prompt.md) |

For local development, `compose.yaml` starts PostgreSQL on host port **5433**; run the Spring backend separately on **8080**. The emulator's debug API URL uses **`10.0.2.2:8080`** to reach the host. A physical phone needs a reachable API URL. Local Google and Firebase configuration files are ignored by Git; see [REGISTER.md](REGISTER.md) and [SYNC.md](SYNC.md). Backend tests use `backend/mvnw`, Android unit/build checks use `android-client/gradlew`, and Android UI flows are in `android-client/.maestro/`.

**Still outside the current end-to-end app:** the friction/warning ladder, therapist report, AI coach, complete encrypted cross-device relay, and real Chrome integration. Some are described in planning docs or work on other branches; they are not present in the code documented here.
