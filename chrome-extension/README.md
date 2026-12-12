# ClemenTime Chrome extension

This WXT/React extension is being built feature by feature. **Currently implemented:** Google sign-in for an existing ClemenTime user, a pending browser pairing request, Android approval with a matching six-digit code, a device-bound opaque session, and sign-out. The toolbar popup shows connection status; browser activity, encrypted sync and dashboard cards are subsequent features.

## Connect a browser

1. Sign in to ClemenTime on Android first. Start the Spring backend and PostgreSQL.
2. Load `.output/chrome-mv3/` as an unpacked Chrome extension after `npm install` and `npm run build`.
3. Click the extension icon, then **Connect with Google**. The setup page opens; sign in with the same Google account as Android. Chrome must be signed in to that account for `chrome.identity.getAuthToken`.
4. On Android, open **Settings → Account and devices → Refresh**. Compare the six-digit code with the setup page and approve. A request expires after ten minutes.
5. The setup page polls for approval and then receives a ClemenTime session. The new browser appears in the Android device list and can be removed there. Removing it revokes its sessions.

The extension cannot create a ClemenTime account. It never receives an account session from Google sign-in alone: Android approval is required. The server stores only a hash of the pairing secret and does not store Google's access token. The code is a visual comparison aid; the separate, high-entropy request token authorizes completion.

## Configuration

`wxt.config.ts` contains the public Chrome OAuth client ID and extension public key. The backend checks that the Google access token was issued to the same Chrome client ID. Override the public backend setting with `GOOGLE_CHROME_CLIENT_ID` if the Chrome OAuth client changes. Google Cloud must associate the OAuth client with this extension's ID; a newly published extension ID may require updating its OAuth client registration.

The default API base is `http://127.0.0.1:8080` for local development. Set `WXT_API_BASE_URL=https://your-api-host` when building for another environment. WXT uses that origin for the manifest host permission and the API client. Non-local HTTP URLs are rejected. Only `identity`, `storage`, and the selected API origin are requested at this stage.

Run `npm run compile` and `npm run build` to validate the extension. The backend pairing integration tests run with `mvn -Dintegration=true test` when PostgreSQL is available. Real Google account selection and Android approval require a configured Chrome browser and signed-in Android app; neither is simulated by the automated tests.
