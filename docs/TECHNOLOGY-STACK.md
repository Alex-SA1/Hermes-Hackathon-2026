# Technology stack

This is the stack implemented in the repository. See [ARCHITECTURE.md](ARCHITECTURE.md) for how the parts interact and [SYNC.md](SYNC.md) for the encrypted relay contract.

| Area | Current project |
|---|---|
| Backend | Java 21, Maven, Spring Boot 4.2, Spring Web MVC and Security, Spring Data JPA/Hibernate, Flyway, PostgreSQL 17 |
| Backend auth | Google ID-token verification for Android, Chrome Identity access-token verification for the extension, revocable opaque device sessions |
| Backend relay | Device-scoped ciphertext queues and cursors in PostgreSQL; Spring WebSocket/STOMP and Firebase Admin SDK for content-free wake-up signals |
| Android | Kotlin 2.2, Gradle/AGP 9, Jetpack Compose and Material 3, Navigation Compose, Room 2.8, WorkManager, Credential Manager, OkHttp WebSocket, Firebase Messaging |
| Android security | Android Keystore protects the saved session and each account's relay key; Room holds readable wellbeing history |
| Chrome extension | WXT 0.21, TypeScript 5.9, React 19, Chrome Manifest V3 identity/storage/alarms/tabs/idle permissions, Web Crypto ECDH/HKDF/AES-GCM |
| Tests | JUnit and Spring Boot integration tests against PostgreSQL, Android JVM tests and builds, TypeScript compile and WXT build; Maestro flows for Android UI |

The backend's live schema contains internal users, external identities, challenges, sessions, registered devices, push tokens, Chrome pairings, and the opaque relay. Earlier readable wellbeing tables from Flyway V3/V4 are removed by V7. Android Room holds apps and classes, pattern events, sessions, reflection, settings, dashboard actions, and the decrypted relay inbox. The extension has Google pairing, a key handoff, host-only browser activity rules, an encrypted outbox and inbox, a compact dashboard popup with quick actions, and a badge catalogue page fed by Android snapshots.

[`compose.yaml`](../compose.yaml) runs PostgreSQL locally on port 5433 by default. Firebase and Google credentials remain in ignored local configuration. The extension's API base URL is configurable through `WXT_API_BASE_URL`; its default is local development at `http://127.0.0.1:8080`.
