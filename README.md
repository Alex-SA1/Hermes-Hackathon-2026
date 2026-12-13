# ClemenTime

> Blockers stop the scroll. We find out why it started.

An Android-first digital wellbeing app for people under 30. It spots compulsive phone use (check-and-close loops, late nights, app switching), adds friction only then, asks *why*, and shows the pattern in a dashboard, badges, a journal and a therapist report.

**Private by design:** usage data stays on the phone. The server only does sign-in, devices and an end-to-end encrypted relay it cannot read. Built at Hermes Hackathon 2026.

| Part | Folder | Role |
|---|---|---|
| Android app | [`android-client/`](android-client) | Detection, friction, dashboard. Source of truth. |
| Chrome extension | [`chrome-extension/`](chrome-extension) | Browsing tracking, sent encrypted to the phone. |
| Backend | [`backend/`](backend) | Google sign-in, devices, encrypted relay. |

## Technologies used

| | |
|---|---|
| **Languages** | Kotlin, Java 21, TypeScript, SQL |
| **Frameworks** | Jetpack Compose + Material 3, Room, WorkManager · Spring Boot 4 (Security, WebSocket/STOMP, JPA, Flyway) · WXT + React 19 · PostgreSQL 17, Docker Compose |
| **APIs** | Android UsageStatsManager, overlay, Keystore · Google Sign-In, Chrome Identity · Firebase Cloud Messaging · Web Crypto (ECDH, AES-GCM) · Chrome `tabs`/`idle`/`storage` |

## Run it

1. `cp .env.example .env && docker compose up -d`
2. `cd backend && ./mvnw spring-boot:run`
3. `cd android-client && ./gradlew installDebug`
4. `cd chrome-extension && npm install && npm run build`, load `.output/chrome-mv3/` unpacked

More: [ARCHITECTURE.md](ARCHITECTURE.md) · [DETECTION.md](DETECTION.md) · [SYNC.md](SYNC.md) · [TECHNOLOGY-STACK.md](TECHNOLOGY-STACK.md)
