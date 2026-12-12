# Synchronization contract

> **Moving to local-first.** This page describes the sync that is implemented today, where the backend stores readable pattern events. Under [ARCHITECTURE.md](ARCHITECTURE.md) it is replaced by an end-to-end encrypted relay: devices upload ciphertext envelopes, the relay queues and signals, and target devices fetch, decrypt, and acknowledge. The unique-ID retries and WebSocket/FCM signals stay; readable resources and the change stream go.

The backend is authoritative for permitted shared records. Each client stores outgoing writes and its incoming cursor locally. Clients may miss WebSocket or FCM signals; they always recover through REST catch-up. The current Android app has no usage detector yet, so `PatternEventOutbox.enqueue` is the integration point for that future feature.

## HTTP API

All routes below require the existing opaque bearer session. Responses should not be cached.

| Route | Purpose |
|---|---|
| `POST /api/v1/pattern-events` | Upload one immutable event with a client UUID, app identity, pattern code, occurrence time, severity, rule version, and short scalar evidence. Returns `201 {id,created:true}` on first write and `200 {id,created:false}` for an identical retry. A reused ID with different data returns `409`. |
| `GET /api/v1/sync/changes?after=0&limit=100` | Return ordered metadata changes, `nextCursor`, and `hasMore` for the authenticated user. Limits are 1–500. |
| `GET /api/v1/apps/{id}` | Fetch an owned app referenced by a change. |
| `GET /api/v1/pattern-events/{id}` | Fetch an owned event referenced by a change. |
| `PUT /api/v1/devices/current/push-token` | Associate the current Android device with an FCM registration token. |
| `DELETE /api/v1/devices/current/push-token` | Remove that token on sign-out. |

The client uses its own UUID for an event before queuing it. It keeps that UUID across retries. The server binds the event to the authenticated session's registered device and resolves the user-owned app by `(platform, externalAppId)`; the client cannot choose a different account or device. Existing event IDs are immutable. The upload records `USER_APP` for a new app and `PATTERN_EVENT` for the event.

## Cursor and signals

`sync_streams` holds one sequence per user. In the same transaction as a feature write, `ChangeRecorder.record` locks that user's stream row, increments the sequence, and inserts `sync_changes`. This makes commit order match cursor order even with concurrent writers. A rollback removes both the feature record and its change. Change rows contain metadata and IDs, not journal text or event payloads.

After commit, the backend sends `{cursor}` on STOMP destination `/user/queue/sync` and a data-only FCM message with `type=sync` and `cursor`. The native WebSocket endpoint is `/ws`; clients authenticate in the STOMP `CONNECT` header with `Authorization: Bearer <session token>`. Only that private subscription is allowed. Signals are hints, so a client fetches from its saved cursor rather than trusting the signaled number.

Android stores its outbox, received change metadata, fetched resources, and cursor per user in `sync.db`. It writes a fetched page and advances the cursor in one SQLite transaction. WorkManager retries uploads and catch-up on connectivity, on sign-in, every 15 minutes, and on WebSocket or FCM signals. A rejected event stays in the outbox marked failed for diagnosis; an accepted event is removed. Unknown resource types remain in the local change log so a later feature can process them.

## Extending sync

For a new synchronized feature, implement its user-owned REST resource endpoint and call `ChangeRecorder.record(userId, resourceType, resourceId, operation)` inside the same transaction as its database write. Add a client resource handler for that type; the shared cursor, signal, and WorkManager flow stay unchanged. Features with private local-only data should not record sync changes. Chrome can use this contract with IndexedDB for its outbox/cursor and the same STOMP subscription after its sign-in flow is implemented.

## Local Firebase configuration

The server reads `FIREBASE_SERVICE_ACCOUNT_PATH` from `backend/.env`; the service-account JSON stays outside Git. Android uses `android-client/app/google-services.json`, which is also ignored. Both files must belong to the same Firebase project. FCM delivery also requires that project's Cloud Messaging API to be enabled. REST and WebSocket catch-up work when FCM delivery is unavailable.
