# Device management

## Chrome pairing (current)

The Chrome extension signs in to Google using Chrome Identity, then sends the resulting Google access token and its installation ID to `POST /api/v1/auth/chrome/pairings`. The backend validates Google's token audience against the configured Chrome OAuth client, finds an **existing** Google identity, and creates a ten-minute pending request. It returns a six-digit comparison code and a separate high-entropy request token; only the hash of that token is stored in PostgreSQL.

Android's Account and devices screen reads `GET /api/v1/devices/chrome-pairings`. The user compares both the six-digit code and the browser public-key fingerprint shown on both devices, then approves or denies the request. Only an authenticated session bound to an active Android device can approve. On approval, Android wraps its account relay key for the browser public key; the server stores only the encrypted handoff. The extension polls `POST /api/v1/auth/chrome/pairings/{id}/complete` using its request token. Before approval it gets `202`; after approval it gets a device-bound opaque bearer session and the encrypted handoff. Chrome then shows the phone public-key fingerprint. The user compares it with Android's recent approval record and confirms before encrypted uploads begin. A denied or expired request cannot complete. Removing the browser revokes its session. See [SYNC.md](SYNC.md) for key handling and encrypted delivery.

Android is the device management screen. The backend accepts registered Android phones, Android tablets, and Chrome extensions. Chrome appears in the list after Android approves its pairing.

## Identity and lifecycle

Each client installation generates a random UUID and keeps it in its own local storage. Android keeps it in private app preferences and excludes it from backup and device transfer. It is an installation identifier, not a hardware identifier, advertising ID, or authentication secret. The backend assigns a separate device UUID and enforces uniqueness on `(user_id, installation_id)`. A sign-in or session restore from the same installation refreshes its name and last-connected time rather than making a duplicate row. Signing in again after removal reactivates that row.

Both Google registration and login require a `device` object alongside `idToken` and `nonce`:

```json
{
  "idToken": "...",
  "nonce": "...",
  "device": {
    "installationId": "8eb1cc25-d0b4-4f75-b9c3-565043157a8a",
    "platform": "ANDROID",
    "deviceType": "PHONE",
    "displayName": "Pixel 9"
  }
}
```

`platform` is `ANDROID` or `CHROME_EXTENSION`. `deviceType` is `PHONE` or `TABLET` for Android, or `BROWSER_EXTENSION` for Chrome. The server validates these combinations and a display name of 1–100 characters. The authentication response includes `deviceId`. The user ID always comes from the verified Google identity or authenticated session, never from the device request.

Flyway migration `V2__registered_devices.sql` creates `registered_devices` and links new auth sessions to a device. Existing sessions remain valid and have a null `device_id` until a client binds the session through `PUT /api/v1/devices/current`. Android does that when restoring an older session. Removal soft deletes the device and revokes every linked session in one transaction. Historical device IDs remain available for future activity references.

## API

All endpoints below require `Authorization: Bearer <accessToken>`.

| Endpoint | Result |
|---|---|
| `GET /api/v1/devices` | `{ "devices": [...] }` for active devices owned by the account, ordered by last-connected time. Each item includes ID, platform, type, name, registration time, last-connected time, and `current`. |
| `PUT /api/v1/devices/current` | Idempotently registers or updates this installation and binds the current session. Accepts the `device` fields directly and returns the device. Useful for sessions created before V2. |
| `DELETE /api/v1/devices/{deviceId}` | Marks an owned device removed and revokes its sessions; returns `204`. Unknown or other users' device IDs return `404`. Removing the current device signs it out. |

In the app, open Today, then the gear, then **Account and devices**. The Android screen lists devices and asks for confirmation before removal. A removed device can sign in again; that reactivates its existing device record. The API uses the user's bearer session for authorization. Platform and device type are client reported metadata, so they do not prove that a request came from Android hardware. A stronger platform attestation mechanism would be needed before enforcing Android-only API access.
