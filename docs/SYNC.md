# Encrypted relay contract

Android Room holds readable wellbeing data. PostgreSQL holds accounts, device metadata, and opaque relay messages. The server never receives a plaintext `PatternEvent`, check-in, journal entry, setting, or dashboard summary. Flyway V6 adds the relay and V7 removes the earlier readable server tables and change stream.

## Pairing and keys

Chrome generates a P-256 ECDH key pair when starting a pairing request. It sends its public key with the existing Google sign-in request and keeps the private key in extension local storage while waiting. Android shows the pairing code **and** the first 12 hexadecimal characters of the public key's SHA-256 fingerprint. The user must compare both values with Chrome before approving.

Android generates one random 256-bit relay key for each account and protects it with Android Keystore AES-GCM. It makes a fresh P-256 key pair for each approval, derives a wrapping key using ECDH and HKDF-SHA-256 (salt = pairing UUID, info = `clem-pairing-v1`), then encrypts the relay key with AES-256-GCM (AAD = pairing UUID). The backend stores only the encrypted handoff. Chrome unwraps it with its pairing private key and stores the relay key in extension local storage. Android keeps the phone public-key fingerprint in its recent approvals; Chrome shows the fingerprint after approval and pauses outgoing relay uploads until the user confirms a match. This second comparison detects a substituted handoff from the server. Removing the browser revokes its server session; a future key rotation feature is needed to prevent a previously paired browser from decrypting ciphertext it has already obtained.

## HTTP API

Every relay route requires a device-bound opaque bearer session. Responses use `Cache-Control: no-store`.

| Route | Request and result |
|---|---|
| `POST /api/v1/relay/messages` | `{id, recipientDeviceId, nonce, ciphertext}`. `id` is a client UUID; nonce is 12 random bytes, and ciphertext is AES-GCM output, both base64url. Returns `{id, sequence, duplicate}`. An identical retry returns the original sequence; reuse with different content returns `409`. |
| `GET /api/v1/relay/messages?after=N&limit=100` | Only messages addressed to the caller's device, ordered by sequence. Returns `{messages, nextCursor, hasMore}`. Limit is 1–100. |
| `POST /api/v1/relay/acknowledgments` | `{cursor}`. Advances this device's acknowledged cursor monotonically and deletes its queued ciphertext through that sequence. Returns `{acknowledgedCursor}`. |

The server derives the sender and account from the session and checks that the target is another active device of the same account. Database foreign keys enforce the same ownership relationship. Each recipient has its own serialized sequence and acknowledgment cursor. It retains a small receipt until delivery and for at least 30 days after upload, so a retry remains idempotent after ciphertext deletion during that window. A recipient can have at most 5,000 queued messages; a message may contain at most 256 KiB of ciphertext. There is no plaintext type, URL, title, or content field in the relay schema.

Each payload is encrypted locally with AES-256-GCM. The AAD is `messageId:senderDeviceId:recipientDeviceId`, so routing metadata cannot be silently changed. The encrypted JSON payload includes its own version, feature type, and stable domain ID. Features can add new payload types without changing the relay API or database schema.

## Delivery and recovery

After the upload transaction commits, the backend sends a content-free STOMP hint to the target device's `/user/queue/relay` subscription and a data-only FCM hint (`type=relay`, `cursor`) to that Android device. The native WebSocket endpoint is `/ws`; the STOMP `CONNECT` header carries a device-bound bearer session. Hints are optional: Android also fetches on sign-in and through periodic WorkManager work.

Chrome persists encrypted messages in `chrome.storage.local` before upload and retries from its WXT background worker. Android fetches, decrypts, and stores each page in the account's Room `relay_inbox` alongside its cursor in one transaction. It acknowledges only after that transaction commits. If the acknowledgment fails, the next worker run retries it before fetching. Chrome's browser tracker now produces `PATTERN_EVENT` payloads; Android validates and merges them into Room's app and pattern tables by stable event ID. Unknown payload types remain in Room for later feature handlers. The relay itself remains payload-agnostic.

Android also publishes a compact `DASHBOARD_SNAPSHOT` to approved Chrome devices. It derives the snapshot from local dashboard repositories and saves an encrypted, ID-stable pending envelope on the phone before upload; successful identical snapshots are skipped. Chrome persists each incoming ciphertext envelope before advancing its local cursor and acknowledging the server. It validates Android as the sender, decrypts the payload, and keeps only the newest readable summary in extension storage. The popup requests a fetch when opened; the background alarm catches up every minute. The popup's last-sync time is the local receipt time, so an offline phone leaves a visibly older summary.

The snapshot now also contains the full badge catalogue and progress: title, kind, symbol, target, current count, description, meaning, and unlock time. Android calculates these from its local actions, check-ins, and PatternEvents. Chrome only displays them. A new pattern event or check-in schedules a phone sync; periodic WorkManager work remains the fallback. No badge data is stored in PostgreSQL. Older snapshots without the catalogue remain readable by the popup and show a waiting state on the badge page.

Chrome quick choices use a third encrypted type, `PROGRESS_ACTION`, with a stable action UUID, action kind, time, and optional completed swap activity and minutes. Chrome saves the action locally before encrypting it, then retries the existing ciphertext outbox. Android validates the Chrome sender, inserts the action into Room by UUID, and sends an encrypted `ACTION_APPLIED` receipt. The phone saves a pending receipt envelope before upload so an interrupted request retries with the same relay message ID and ciphertext. Chrome shows a phone-confirmed state only after that receipt arrives. Android's next `DASHBOARD_SNAPSHOT` supplies the resulting counts and badge progress. No plaintext action or receipt enters the server schema.

The relay key is local to Android and approved browsers. Losing the phone and its Keystore key loses the ability to decrypt queued messages; an encrypted backup and key rotation are separate future work.

## Firebase configuration

The server reads `FIREBASE_SERVICE_ACCOUNT_PATH` from `backend/.env`; the service-account JSON stays outside Git. Android uses the ignored `android-client/app/google-services.json`. REST polling still works if FCM is unavailable.
