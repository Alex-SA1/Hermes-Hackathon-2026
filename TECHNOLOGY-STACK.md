# Technology stack

This is the proposed stack for the Android app, Chrome extension, and shared backend.

## Backend

| Area | Technology |
|---|---|
| Language and build | Java 21, Maven 3.9.x with Maven Wrapper |
| Application and API | Spring Boot 3.5.x, Spring Web MVC, Jackson, Bean Validation |
| Authentication | Spring Security, JWT bearer tokens |
| Database | PostgreSQL 17, Spring Data JPA, Hibernate, Flyway migrations |
| Live updates | Spring WebSocket, STOMP, Spring Simple Broker |
| Push notifications | Firebase Admin SDK and Firebase Cloud Messaging (FCM) |
| Tests | JUnit 5, Mockito, Spring Boot Test |

## Android app

| Area | Technology |
|---|---|
| Language and build | Kotlin 2.2.21, Gradle Wrapper 8.13, Android Gradle Plugin 8.11.1 |
| Android SDK | compileSdk 36, targetSdk 36, proposed minSdk 26 |
| UI | Jetpack Compose, Material 3, Compose Navigation |
| App state and background work | ViewModel, Coroutines, Flow, WorkManager |
| Dependency injection | Hilt |
| Networking | Retrofit, OkHttp, STOMP over WebSocket; STOMP client library still to be selected |
| Local storage | Room, DataStore |
| Usage monitoring | Android UsageStatsManager |
| Push notifications | Firebase Messaging SDK |
| Tests | JUnit, AndroidX Test, Compose UI Test |

## Chrome extension

| Area | Technology |
|---|---|
| Language and build | TypeScript 5.x, Vite, npm |
| Platform | Chrome Manifest V3 |
| UI and styling | React, Tailwind CSS |
| Background processing | Extension service worker |
| Networking | Fetch API, WebSocket, `@stomp/stompjs` |
| Local storage | IndexedDB, `chrome.storage` |
| Browser monitoring | Chrome tabs, windows, idle, and webNavigation APIs as needed |

## Shared services and configuration

PostgreSQL stores shared application data. Spring Boot serves the REST API at `/api/v1` and the WebSocket endpoint at `/ws`. Firebase Cloud Messaging sends push signals to Android devices. Local development uses PostgreSQL at `localhost:5432` (database `wellbeing`) and Spring Boot at `http://localhost:8080`; the Android emulator reaches the host through `10.0.2.2:8080`. Production connections use HTTPS and WSS.

The backend receives database settings, JWT signing credentials, and Firebase credentials through environment configuration. Android and the extension each need an API URL and WebSocket URL. The Android app uses the Firebase project configuration; the backend uses a service account. Keep private keys and real user data out of the repository.

Pin dependency versions when bootstrapping each project. Commit the Maven and Gradle wrappers, the extension's `package-lock.json`, and an `.env.example` for local configuration. Use the Compose and Firebase BoMs for their Android libraries.
