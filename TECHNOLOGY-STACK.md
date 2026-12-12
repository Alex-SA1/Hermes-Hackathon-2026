# Technology stack

> The target architecture is local-first: Room on Android is the source of truth and the backend becomes auth plus an encrypted relay. See [ARCHITECTURE.md](ARCHITECTURE.md). The tables below record what exists today.

This document records the stack in the projects currently created in this repository. Authentication, device management, and sync are implemented in the backend and Android app; the broader wellbeing features in [ARCHITECTURE.md](ARCHITECTURE.md) remain planned.

## Backend (`backend/`)

| Area | Current project |
|---|---|
| Language and build | Java 21, Maven Wrapper 3.10.3 |
| Application | Spring Boot 4.2.0 with Spring Web MVC and Spring Security starters |
| Google registration | Spring Security OAuth2 JOSE for Google ID token verification; opaque bearer sessions |
| Database | PostgreSQL, Spring Data JPA with Hibernate, Spring Boot Flyway starter, and Flyway PostgreSQL support |
| Sync and push | Spring WebSocket/STOMP, Firebase Admin Java SDK 9.12.0, user-scoped PostgreSQL change stream |
| Tests | Spring Boot Web MVC, Security, and Flyway test starters; JUnit Jupiter token verification and PostgreSQL integration tests |
| Other dependency | Lombok annotation processor |

The backend now includes idempotent pattern-event upload, a durable change cursor, WebSocket/FCM signals, and device push tokens. Flyway V1-V4 define the data model. Check-in, journal, settings, and classification product APIs remain planned. See [SYNC.md](SYNC.md).

## Android app (`android-client/`)

| Area | Current project |
|---|---|
| Language and build | Kotlin 2.2.10, Gradle Wrapper 9.6.0, Android Gradle Plugin 9.5.3 |
| Android SDK | `compileSdk` 37, `targetSdk` 37, `minSdk` 26 (Android 8, for built-in date/time types, variable font weights and overlay windows); Java 11 source and target compatibility |
| UI | Jetpack Compose, Material 3, Activity Compose, Roboto Flex, AndroidX Core KTX, Lifecycle Runtime KTX; Compose BoM 2026.02.01 |
| Navigation | Navigation Compose 2.10.2; icons are Material Symbols Rounded drawables (Apache 2.0), not a library |
| Local data | Room 2.8.5 with KSP 2.3.15; one database file per account, schema history in `android-client/app/schemas/` |
| Dependency injection | Hand-written `AppContainer`, created by `ClementineApplication` |
| Google registration | Credential Manager 1.6.0 and Google ID SDK 1.1.1; Android Keystore for local session token storage |
| Sync | SQLite outbox/inbox and cursor, WorkManager 2.12.0, OkHttp 5.5.1 WebSocket, Firebase Messaging BoM 35.3.0 |
| Tests | JUnit 4 on the JVM; AndroidX JUnit and Compose UI tests on a device (`./gradlew connectedDebugAndroidTest`); Maestro flows in `android-client/.maestro/` |

The app provides registration, login, device management, and sign-out. It now stores pending pattern events, fetched resources, and a per-account cursor locally; WorkManager performs background retries and catch-up. The signed-in app has four tabs (Today, Swaps, Journal, Badges) plus Settings, with empty states until features fill them. Room holds apps and classes, pattern events, check-ins, journal entries and settings; nothing in Room is sent to the server. A foreground service reads UsageStatsManager and records pattern events on the phone; see [DETECTION.md](DETECTION.md). DataStore remains planned.

## Browser extension (`chrome-extension/`)

| Area | Current project |
|---|---|
| Language and package management | TypeScript 5.9.3, npm with `package-lock.json` |
| Extension framework and build | WXT 0.21.3 manages extension entry points, generates the browser manifest, and provides the development, build, and zip commands |
| UI | React and React DOM 19.2.4 through `@wxt-dev/module-react`, plain CSS |
| Entry points | WXT popup, background script, and example content script |
| Browser tooling | `web-ext` 10.5.0; WXT scripts for Chrome and Firefox builds |

The extension is still the WXT React starter. `wxt.config.ts` enables the React module, and the files under `entrypoints/` define the popup, background script, and content script. The background script logs a message, the example content script matches Google pages, and the popup shows the starter counter. Tailwind CSS, activity monitoring, local storage, API calls, and WebSocket/STOMP support have not been added. No custom manifest configuration is present.

## Local database and configuration

[`compose.yaml`](compose.yaml) defines a PostgreSQL 17 container with a persistent volume and health check. It binds container port 5432 to `127.0.0.1:${POSTGRES_PORT:-5433}`. The root and backend `.env.example` files use database `wellbeing` and host port 5433. Authentication and device management are documented in [REGISTER.md](REGISTER.md) and [DEVICES.md](DEVICES.md). Shared behavior APIs, WebSocket endpoints, and Firebase configuration do not exist yet.
