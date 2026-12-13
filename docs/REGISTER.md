# Google registration

Android registration uses Credential Manager to obtain a Google ID token. The backend verifies its signature, issuer, expiration, audience, and a one-time nonce before creating an internal user and a separate Google identity. A returning Google identity signs into the same user. Email is profile data, not an account key; accounts are never linked by matching email alone.

The Android start screen offers **Create account with Google** and **Sign in with Google**. Login uses the same Google verification and one-time challenge but accepts only an existing Google identity. It creates a new session for that internal user without creating another user or identity. An unknown identity receives `401` and can use the registration action. Both actions register this Android installation and bind the session to its device record; see [DEVICES.md](DEVICES.md).

## Required Google configuration

The repository root contains a **Web application** OAuth client JSON as well as two installed-app clients. The Web client ID is configured in `android-client/gradle.properties` and the local, ignored `backend/.env`. The same ID can be overridden with the `GOOGLE_WEB_CLIENT_ID` environment variable. The client ID is public configuration; the client secret and service account key are not used by the app or registration API.

Configure an Android OAuth client for package `com.example.android_client` and the signing certificate SHA-1 in Google Cloud. For this machine's current debug keystore, `signingReport` printed `01:95:D1:D9:3C:20:A0:2A:95:F0:0C:FE:8E:87:74:14:C2:E9:60:C7`. A different developer machine or release signing key needs its own SHA-1. The root service account JSON is not used by registration.

## Local run

The Android emulator reaches the host through `10.0.2.2`, which is the debug app's default API host. The Android app does not use local device discovery. Start PostgreSQL with `docker compose up -d postgres`, then run `mvn spring-boot:run` from `backend/` before launching Android from Android Studio. Docker Compose starts PostgreSQL only; it does not start the Spring backend. The challenge endpoint must respond at `http://localhost:8080/api/v1/auth/google/challenges` on the host. A physical phone needs a reachable host API URL supplied with `-PapiBaseUrl=...`.

On Android 17 (API 37), starting either Google authentication action against an emulator or LAN API address prompts for Nearby devices access. Allow it: Android requires `ACCESS_LOCAL_NETWORK` for apps targeting API 37 to connect to local addresses such as `10.0.2.2`. Without it, the challenge request times out even though the backend is healthy. This permission is declared only in debug builds and is requested only when the configured API host is on a private network. If denied, allow Nearby devices for ClemenTime in Android app settings and retry.

If host networking or firewall settings block the emulator's `10.0.2.2` alias, `powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\scripts\run-android-local.ps1` is an optional ADB reverse workaround. It starts the local services, forwards device port 8080 to the host, installs a debug build configured for `127.0.0.1`, and launches the app. The forwarding must be renewed after restarting the emulator. Backend logs go to `.local/` when the script starts it.

The debug build permits cleartext traffic for local development. Release builds require `-PreleaseApiBaseUrl=https://YOUR_API_HOST` for a usable backend connection.

The registration button is disabled if the Android Web client ID is missing. The backend returns `503` from the registration endpoint if its Web client ID is missing. Each developer running the backend needs that ID in their environment or `backend/.env`.

## API contract

| Endpoint | Purpose |
|---|---|
| `POST /api/v1/auth/google/challenges` | Returns `{ "nonce": "...", "expiresAt": "..." }`. The nonce expires after five minutes and can be consumed once. |
| `POST /api/v1/auth/google` | Accepts `idToken`, `nonce`, and a required `device` descriptor. Returns `201` for a new user or `200` for a returning identity, with `accessToken`, `tokenType`, `expiresAt`, `user`, `deviceId`, and `newUser`. Invalid tokens or challenges return `401`. |
| `POST /api/v1/auth/google/login` | Accepts the same Google token, nonce, and device descriptor. Returns `200` and a new device-bound session for an existing identity; returns `401` for an unknown identity, invalid token, or challenge. |
| `GET /api/v1/users/me` | Returns the current user for a valid `Authorization: Bearer <accessToken>` header. |
| `DELETE /api/v1/auth/sessions/current` | Revokes the current bearer session and returns `204`. |

A saved session opens the app immediately, without waiting for the server, because the data is on the phone. The session is then checked in the background: a `401` or `403` signs the user out, while a lost connection does not.

The access token is an opaque 256-bit random value. Only its SHA-256 digest is stored in PostgreSQL; it expires after 30 days and can be revoked. Android encrypts it with a nonexportable Android Keystore key and disables app backup. Registration and session endpoints return no credentials in logs or URLs. HTTPS is required outside local development.

## Tracing a registration attempt

Android logs each stage under `ClemRegistration` and every API call under `ClemAuthApi`. In Android Studio Logcat, filter for those tags. From a terminal with `adb` on `PATH`, run `adb logcat -s ClemRegistration:I ClemAuthApi:I`. The backend logs API start, completion, status, duration, and Google verification outcomes. The same `requestId` appears in Android and backend logs for the challenge and token exchange; the backend also returns it in `X-Request-Id`. These logs contain no ID tokens, session tokens, nonces, account emails, or client secrets.

## Data model

`app_users` holds stable internal IDs and display names. `external_identities` maps provider and provider subject to a user, with a unique `(provider, provider_subject)` constraint; it can hold other login providers later. `auth_challenges` stores hashed one-time nonces. `auth_sessions` stores hashed, revocable session tokens. User IDs, not Google subjects or email addresses, should be foreign keys for future product features.
