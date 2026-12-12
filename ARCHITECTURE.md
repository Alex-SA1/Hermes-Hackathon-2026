# Application architecture

This is the proposed architecture for the digital wellbeing app. Android and Chrome monitor activity and apply local rules. A Spring Boot backend stores shared data and synchronizes the clients through PostgreSQL.

```mermaid
flowchart LR
  A[Android app] <-->|REST and STOMP/WebSocket| B[Spring Boot backend]
  C[Chrome extension] <-->|REST and STOMP/WebSocket| B
  B --> D[(PostgreSQL)]
  B --> E[Firebase Cloud Messaging]
  E -->|Push signal| A
```

## Backend

The backend is one Spring Boot application and one deployment. Google registration verifies an ID token and issues a revocable opaque bearer session. Internal users and external login identities are separate records so other identity providers can be added without changing user IDs. The remaining REST endpoints, shared records, and STOMP or FCM change signals are proposed. Flyway manages database changes.

Organize backend code by feature. The main responsibilities are:

| Feature | Responsibility |
|---|---|
| Identity and devices | Users, authentication, registered devices, push tokens |
| Monitoring and behavior | Accept usage events, correlate activity across devices, evaluate shared rules |
| Interventions and habits | Nudges, cooldowns, check-ins, goals, and completions |
| Reflection and analytics | Permitted history, usage summaries, and dashboards |
| Gamification | Badges and personal records, without points or XP |
| Sync and notifications | Change history, cursors, WebSocket signals, and FCM delivery |

Each feature owns its API, application logic, and persistence code. Controllers call application services; services coordinate transactions and use Spring Data JPA repositories for persistence. Flyway owns the schema, and Hibernate validates entity mappings without creating tables. API responses use DTOs rather than JPA entities. Features interact through their application APIs or events. A user-controlled therapist export is a possible later feature.

Within `backend/src/main/java/system/backend/<feature>`, code is grouped by responsibility: `api` contains controllers and HTTP error mapping; `application` contains orchestration and transaction boundaries; `domain` contains feature concepts when needed; `persistence/entity` contains JPA mappings; and `persistence/repository` contains Spring Data repositories and database-specific queries. Authentication also has `security` for the bearer filter and route policy. Controllers do not perform persistence, services do not embed SQL, and JPA entities do not become API responses. New features should use this grouped structure when they grow beyond a few classes.

The device feature follows the same feature-first package structure under `backend/src/main/java/system/backend/devices`. A client installation has a random local identifier, while the backend owns the registered device ID. Authentication links each new session to a device; removing a device revokes its sessions. Android provides the management UI. The extension has no sign-in yet, but the backend accepts its platform and device type when that client flow is added. See [DEVICES.md](DEVICES.md).

The remaining foundation schema is in Flyway V3. It adds user-scoped apps and classifications, pattern events with related apps, check-ins, journal entries, and user settings. Each has a JPA mapping in its own feature package (`apps`, `patterns`, `reflection`, or `settings`). Cross-account references are rejected by composite foreign keys. Flyway V4 adds a serialized per-user change stream and device push tokens. Pattern-event upload and sync are implemented; other feature APIs remain planned. See [DATA-MODEL.md](DATA-MODEL.md) and [SYNC.md](SYNC.md).

## Android app

The Android app uses Compose for its UI, ViewModels for screen state, and repositories backed by Room for local data. UsageStatsManager collects device usage when the user has granted usage access. Local rules can detect behavior and show interventions without a network connection when Android allows background execution.

The app sends permitted changes to the backend and receives changes through REST, WebSocket signals, and FCM. WorkManager retries pending work. DataStore holds small settings; Room holds structured local data. Monitoring latency and background behavior need testing on actual devices.

## Chrome extension

The extension uses React and TypeScript for its popup UI, Tailwind CSS for styling, and Vite to build it. The Manifest V3 service worker observes tab, navigation, focus, and idle events through Chrome APIs. Local rules evaluate that activity. The popup provides settings and status. IndexedDB stores structured local data, pending changes, and the sync cursor; `chrome.storage` holds small extension settings.

The service worker may be suspended, so the extension persists its state and reconnects when it wakes. It fetches missed changes through REST after reconnecting. It does not collect page content unless a feature explicitly requires it.

## Synchronization and data flow

REST is used to write data and fetch missed changes. STOMP/WebSocket and FCM signal that new changes are available; clients use their saved cursor to fetch those changes. The backend is authoritative for synchronized records, while private local data stays on the device.

1. A client records activity locally and applies its local rules.
2. The client sends permitted events to the backend with a unique event ID so retries do not duplicate them.
3. The backend stores the event and its sync change in one database transaction.
4. The backend signals other clients through WebSocket or FCM.
5. Each client fetches changes after its saved cursor, applies them locally, and advances the cursor.

If a client is offline or misses a signal, it retries pending writes and fetches changes when it reconnects.
