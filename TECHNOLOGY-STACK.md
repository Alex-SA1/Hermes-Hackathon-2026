# Technology stack

This document records the stack in the projects currently created in this repository. Authentication and device management are implemented in the backend and Android app; the broader wellbeing features in [ARCHITECTURE.md](ARCHITECTURE.md) remain planned.

## Backend (`backend/`)

| Area | Current project |
|---|---|
| Language and build | Java 21, Maven Wrapper 3.10.3 |
| Application | Spring Boot 4.2.0 with Spring Web MVC and Spring Security starters |
| Google registration | Spring Security OAuth2 JOSE for Google ID token verification; opaque bearer sessions |
| Database | PostgreSQL, Spring Data JPA with Hibernate, Spring Boot Flyway starter, and Flyway PostgreSQL support |
| Tests | Spring Boot Web MVC, Security, and Flyway test starters; JUnit Jupiter token verification and PostgreSQL integration tests |
| Other dependency | Lombok annotation processor |

The backend has Google registration and login, device-bound sessions, a current-user endpoint, and device management APIs. Flyway V1–V3 and Spring Data JPA define users, identities, sessions, devices, user apps and classifications, pattern events, check-ins, journals, and settings. The new wellbeing records are storage foundations; their product APIs are not implemented yet. `application.yaml` reads database settings and the Google Web OAuth client ID from environment configuration and optionally imports a local `.env` file.

## Android app (`android-client/`)

| Area | Current project |
|---|---|
| Language and build | Kotlin 2.2.10, Gradle Wrapper 9.6.0, Android Gradle Plugin 9.5.3 |
| Android SDK | `compileSdk` 37, `targetSdk` 37, `minSdk` 24; Java 11 source and target compatibility |
| UI | Jetpack Compose, Material 3, Activity Compose, Roboto Flex, AndroidX Core KTX, Lifecycle Runtime KTX; Compose BoM 2026.02.01 |
| Google registration | Credential Manager 1.6.0 and Google ID SDK 1.1.1; Android Keystore for local session token storage |
| Tests | JUnit 4, AndroidX JUnit, Espresso, Compose UI test dependencies |

The app shows a Clementine welcome screen with Google registration and login. It exchanges the Google ID token with the backend, restores its session on launch, registers its installation, lists and removes account devices, and supports sign-out. Navigation, ViewModels, Room, DataStore, WorkManager, Hilt, usage monitoring, and Firebase Messaging have not been added.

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
