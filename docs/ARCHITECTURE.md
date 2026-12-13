# Application architecture

ClemenTime is **local-first**. The user's data is stored and processed on their own devices. The Android phone is the source of truth: it collects usage, runs detection, shows interventions, and builds the dashboard, badges, journal, and therapist report. The Spring Boot backend only signs users in, keeps the device list, and relays end-to-end encrypted messages between the user's devices. It cannot read what it relays. The planned AI coach is the one exception: it runs on our own server and reads the minimal summary in each request.

```mermaid
flowchart LR
  A[Android app<br/>Room = source of truth] <-->|Encrypted envelopes over REST and STOMP/WebSocket| B[Spring Boot relay]
  C[Chrome extension] <-->|Encrypted envelopes| B
  B --> D[(PostgreSQL:<br/>users, devices, relay queue)]
  B --> E[Firebase Cloud Messaging]
  E -->|Push signal, no content| A
```

## Why local-first

- **Privacy is the product.** Usage patterns, check-ins, and journal entries are never stored on our servers in readable form. There is no stored history to sell, leak, or hand over. What leaves the phone: sign-in, encrypted device sync, and AI coach messages (processed, never stored).
- **GDPR-friendly by design.** The server holds only account data (internal user ID, Google identity, device list) and ciphertext it cannot decrypt. Detection and reports run on the device, so there is no server-side profiling of the user.
- **Works offline.** Detection and friction never wait for the network.

Trade-offs we accept and plan for:

| Trade-off | Plan |
|---|---|
| Losing the phone loses history | Optional encrypted backup, with the key held by the user. Later feature. |
| Cross-device sync needs keys on each device | Devices exchange keys when a new device is paired from the phone. |
| The AI coach needs a model too big for a phone | An in-house open model on our own server that processes and never stores. See [AI coach](#ai-coach-planned). |

## Backend (relay)

The backend is one Spring Boot application and one deployment. It has three jobs:

| Feature | Responsibility |
|---|---|
| Identity and devices | Google registration, opaque bearer sessions, registered devices, push tokens |
| Relay | Accept encrypted envelopes from one of the user's devices, queue them for the user's other devices, delete them once every target device has acknowledged them |
| Signals | WebSocket and FCM hints that new envelopes are waiting |

Google registration verifies an ID token and issues a revocable opaque bearer session. Internal users and external login identities are separate records so other identity providers can be added without changing user IDs. Flyway manages the schema.

The backend does not evaluate rules, generate reports, or store pattern events, check-ins, journal entries, or settings in readable form. An envelope carries only routing metadata in clear text: sender device, target device, a client UUID for deduplication, a size, and timestamps. The payload is ciphertext.

Within `backend/src/main/java/system/backend/<feature>`, code is grouped by responsibility: `api` contains controllers and HTTP error mapping; `application` contains orchestration and transaction boundaries; `domain` contains feature concepts when needed; `persistence/entity` contains JPA mappings; and `persistence/repository` contains Spring Data repositories and database-specific queries. Authentication also has `security` for the bearer filter and route policy. Controllers do not perform persistence, services do not embed SQL, and JPA entities do not become API responses.

Devices follow the same structure under `backend/src/main/java/system/backend/devices`. A client installation has a random local identifier, while the backend owns the registered device ID. Removing a device revokes its sessions and drops its queued envelopes. See [DEVICES.md](DEVICES.md).

Flyway V6 adds per-device encrypted relay queues; V7 removes the earlier readable wellbeing and change-stream tables. Android Room holds the readable records. See [DATA-MODEL.md](DATA-MODEL.md) and [SYNC.md](SYNC.md).

## AI coach (planned)

The coach is not built yet. The app has a scripted demo screen only.

- **Where it runs.** An in-house open model on our own server. No third-party AI.
- **Opt-in.** Nothing is sent unless the user turns the coach on. It is the paid tier.
- **Payload.** Only minimal summaries, for example "3 late-night loops, mood: bored". Never raw app or usage data.
- **Retention.** Each request is processed and never stored, logged or used for training. It goes only between the user and our agent.
- **Safety.** Follows the OWASP Top 10 for LLM applications: input is untrusted (prompt-injection defense), output is filtered, and there is a crisis escalation path.

Unlike the relay, the coach reads what it receives, so its messages are not end-to-end encrypted against our server.

## Android app

The Android app uses Compose for its UI, ViewModels for screen state, and repositories backed by Room. **Room is the source of truth** for apps and classes, pattern events, check-ins, journal entries, settings, badges, and derived stats. DataStore holds small preferences. UsageStatsManager collects device usage when the user has granted usage access.

Everything runs on the phone:

- **Detection.** Rules turn raw usage into `PatternEvent {app, pattern, time, severity}` using the user's personal baseline.
- **Friction and nudges.** The intention gate, challenges, and the warning ladder react to local events with no network round trip.
- **Dashboard, badges, reflection.** All read local events and check-ins.
- **Therapist report.** Generated and exported on the device. Private entries are filtered before export. Nothing is uploaded.

The phone holds a random account relay key encrypted under Android Keystore. During Chrome approval it wraps that key for the extension's public key. WorkManager fetches encrypted envelopes, decrypts them, and commits them to a durable Room inbox before acknowledging. Feature handlers then merge browser patterns and deliberate actions through their repositories. Monitoring latency and background behavior need testing on actual devices.

## Chrome extension

The extension uses React and TypeScript for its popup, badge catalogue, and settings UI and WXT to build them. It signs in with Google and waits for Android approval. Its public key is part of that pairing, and Android sends back an encrypted relay key. The WXT background worker observes active tab hostnames, focus, and idle state, applies local browser rules, and queues PatternEvents in a durable encrypted outbox. Quick urge and swap actions use the same outbox. Android imports these into Room and sends an encrypted confirmation for each action. Android also calculates a dashboard snapshot including the full badge catalogue and progress, then sends it through the encrypted relay. The popup shows phone-calculated stats and quick actions; the separate badge page shows catalogue and details.

`chrome.storage.local` holds the session, relay key, tracking state, and pending ciphertext. The service worker may be suspended, so it retries pending envelopes and samples activity when it wakes. Browser event collection uses site hostnames only; it never collects page content, paths, queries, or titles.

## Data flow

1. A device records activity locally and applies its local rules.
2. To share something with the user's other devices, it encrypts the payload and uploads an envelope with a unique client UUID so retries do not duplicate it.
3. The relay stores the envelope and signals the target devices through WebSocket or FCM.
4. Each target device fetches waiting envelopes, decrypts them, applies them to its local store, and acknowledges them.
5. The relay deletes an envelope once every target device has acknowledged it.

If a device is offline or misses a signal, it retries pending uploads and fetches waiting envelopes when it reconnects.
