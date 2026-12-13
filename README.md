# ClemenTime

> Blockers stop the scroll. We find out why it started.

ClemenTime is an Android-first digital wellbeing app for people under 30. Instead of blocking apps all the time, it detects compulsive phone-use patterns (check-and-close loops, late-night use, rapid app switching, swapping one app for another), adds friction only when use looks compulsive, and asks *why* you opened the app. Over time it helps you understand the source of the habit through a dashboard, badges, a private journal, healthier "swaps", and a report you can share with a therapist.

Privacy is the core promise. ClemenTime is **local-first**: your usage data is stored and analysed on your phone. The server only handles sign-in, your device list, and an **end-to-end encrypted relay** that syncs your phone with the Chrome extension. It cannot read what it relays.

**Built at Hermes Hackathon 2026.**

## What's in this repository

| Part | Folder | What it does |
|---|---|---|
| Android app | [`android-client/`](android-client) | Collects usage, runs pattern detection on the device, shows friction and nudges, dashboard, badges, journal and therapist report. The phone is the source of truth. |
| Chrome extension | [`chrome-extension/`](chrome-extension) | Tracks browsing by site hostname only, detects long and compulsive browsing, and shows a summary calculated on the phone. |
| Backend (relay) | [`backend/`](backend) | Google sign-in, device registration, and an encrypted message relay between the user's devices. |
| AI coach (planned) | | An opt-in coach that runs on an in-house open model on our own server and receives only minimal summaries. A scripted demo screen is in the app today. |

More detail: [ARCHITECTURE.md](ARCHITECTURE.md), [TECHNOLOGY-STACK.md](TECHNOLOGY-STACK.md), [SYNC.md](SYNC.md), [DETECTION.md](DETECTION.md).

## Technologies used

### Languages
- Kotlin (Android app)
- Java 21 (backend)
- TypeScript (Chrome extension)
- SQL (PostgreSQL schema via Flyway migrations)

### Frameworks and libraries
- **Android:** Jetpack Compose, Material Design 3, Navigation Compose, Room (SQLite), WorkManager, AndroidX Credential Manager with Google Identity, OkHttp (REST and WebSocket), Firebase Cloud Messaging, Gradle with KSP
- **Backend:** Spring Boot 4.2, Spring Web MVC, Spring Security (OAuth2 JOSE for Google token verification), Spring WebSocket / STOMP, Spring Data JPA with Hibernate, Flyway, Firebase Admin SDK, Lombok, Maven
- **Chrome extension:** WXT, React 19, Chrome Manifest V3
- **Database and infrastructure:** PostgreSQL 17, Docker Compose
- **Testing:** JUnit, Spring Boot integration tests, Node test runner, Maestro (Android UI flows)

### APIs
- **Android platform:** UsageStatsManager (usage access), foreground service, overlay (`SYSTEM_ALERT_WINDOW`) for friction screens, Android Keystore
- **Google:** Google Sign-In (ID tokens) on Android, Chrome Identity API (`chrome.identity`) for the extension
- **Firebase Cloud Messaging:** content-free push signals that new encrypted messages are waiting
- **Chrome extension APIs:** `tabs`, `idle`, `storage`, `alarms`, `notifications`, `identity`
- **Web Crypto API:** ECDH key exchange, HKDF and AES-GCM for end-to-end encryption between devices
- **Own REST + STOMP/WebSocket API:** sign-in, devices, Chrome pairing and the encrypted relay

## Running it locally

1. **Database:** copy `.env.example` to `.env`, then `docker compose up -d` (PostgreSQL on port 5433).
2. **Backend:** `cd backend && ./mvnw spring-boot:run` (tests: `./mvnw test`).
3. **Android:** open `android-client/` in Android Studio, or `./gradlew installDebug` (tests: `./gradlew test`).
4. **Chrome extension:** `cd chrome-extension && npm install && npm run build`, then load `.output/chrome-mv3/` as an unpacked extension. See [chrome-extension/README.md](chrome-extension/README.md) for pairing with the phone.

Google and Firebase credentials are kept in local, git-ignored configuration.
