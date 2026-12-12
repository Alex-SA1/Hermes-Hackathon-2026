# ClemenTime Chrome extension

This WXT/React extension is being built feature by feature. It currently supports Google sign-in for an existing ClemenTime account, Android approval with a matching code and key fingerprint, a device-bound opaque session, encrypted relay-key handoff, and a durable ciphertext outbox with retry. The toolbar popup shows connection status. Browser activity capture, Android event dispatch, and dashboard cards are subsequent feature steps.

## Connect a browser

1. Sign in to ClemenTime on Android first. Start Spring Boot and PostgreSQL.
2. Run `npm install` and `npm run build`, then load `.output/chrome-mv3/` as an unpacked Chrome extension.
3. Click the extension icon, then **Connect with Google**. Chrome must be signed in to the same Google account used on Android for `chrome.identity.getAuthToken`.
4. On Android, open **Settings → Account and devices → Refresh**. Compare both the six-digit code and 12-character key fingerprint with the setup page before approving. The request expires after ten minutes.
5. The setup page polls for approval and unwraps the relay key. Compare the **phone key fingerprint** it shows with Android's **Recently approved phone keys**, then confirm the match in Chrome. Encrypted uploads stay paused until this confirmation. The browser appears in Android's device list and can be removed there; removal revokes its sessions.

The extension cannot create a ClemenTime account. The server stores a hash of the pairing secret and an encrypted relay-key handoff, never the Google access token or the unwrapped relay key. The code and fingerprint let the user check the pairing out of band. The high-entropy request token authorizes completion.

## Configuration and checks

`wxt.config.ts` contains the public Chrome OAuth client ID and extension public key. The backend checks that the Google access token was issued to this client. Override `GOOGLE_CHROME_CLIENT_ID` if the Chrome OAuth client changes. A different published extension ID may need a corresponding OAuth client registration.

The default API base is `http://127.0.0.1:8080` for local development. Set `WXT_API_BASE_URL=https://your-api-host` for another environment. WXT uses that origin for the manifest host permission and the API client. Non-local HTTP URLs are rejected. The extension requests `identity`, `storage`, `alarms`, and the selected API origin.

Run `npm run compile` and `npm run build`. Backend pairing and relay integration tests run with `mvn -Dintegration=true test` when PostgreSQL is available. The live Google chooser and Android approval have not been tested by the automated suite.
