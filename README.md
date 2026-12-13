# ClemenTime 🍊⏰

**Blockers stop the scroll. We find out why it started.**

ClemenTime is an Android-first digital wellbeing app for people under 30. It spots compulsive phone habits (quick check-and-close loops, late-night scrolling, app hopping), adds friction only when use looks compulsive, and asks *why* you opened the app. A dashboard, badges, a private journal and a therapist report help you fix the cause, not just block the app.

**Private by design:** your data stays on your phone. The server only handles sign-in and an end-to-end encrypted sync with the Chrome extension, so it can't read anything it passes along.

## Technologies

| | |
|---|---|
| **Languages** | Kotlin, Java 21, TypeScript, SQL |
| **Android app** | Jetpack Compose, Material 3, Room, WorkManager, OkHttp |
| **Backend** | Spring Boot 4 (Web, Security, WebSocket/STOMP, Data JPA), Flyway, PostgreSQL 17, Docker |
| **Chrome extension** | WXT, React 19, Manifest V3 |
| **APIs** | Android UsageStatsManager and Keystore, Google Sign-In, Chrome Identity, Firebase Cloud Messaging, Web Crypto (ECDH + AES-GCM) |

## Repo

`android-client/` Android app · `backend/` sign-in and encrypted relay · `chrome-extension/` browser extension. Details in [ARCHITECTURE.md](docs/ARCHITECTURE.md).
