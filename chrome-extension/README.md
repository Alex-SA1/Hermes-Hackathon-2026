# ClemenTime Chrome extension

This WXT/React extension connects an existing ClemenTime account through Google sign-in and Android approval. Android remains the control plane: it approves or removes the browser, holds readable history, and manages app classes. The extension records browser pattern events locally and sends only encrypted payloads through the server relay. Its popup shows a compact summary calculated on Android.

## Connect a browser

1. Sign in to ClemenTime on Android first. Start Spring Boot and PostgreSQL.
2. Run `npm install` and `npm run build`, then load `.output/chrome-mv3/` as an unpacked Chrome extension.
3. Click the extension icon, then **Connect with Google**. Chrome must be signed in to the same Google account used on Android for `chrome.identity.getAuthToken`.
4. On Android, open **Settings → Account and devices → Refresh**. Compare both the six-digit code and 12-character key fingerprint with the setup page before approving. The request expires after ten minutes.
5. The setup page polls for approval and unwraps the relay key. Compare the **phone key fingerprint** it shows with Android's **Recently approved phone keys**, then confirm the match in Chrome. Encrypted uploads stay paused until this confirmation. The browser appears in Android's device list and can be removed there; removal revokes its sessions.

The extension cannot create a ClemenTime account. The server stores a hash of the pairing secret and an encrypted relay-key handoff, never the Google access token or the unwrapped relay key. The code and fingerprint let the user check the pairing out of band. The high-entropy request token authorizes completion.

## Live demo triggers

After Android approves the extension and the phone key is confirmed, open the popup's **Try a browser pause** section. **Long Instagram visit** and **Rapid site switching** send explicitly marked `chrome-demo-1` PatternEvents through the same encrypted relay as real browser events. Each button opens the regular interactive browser pause in a new tab; Chrome also shows a notification when allowed. Choose **Take a break** or **Continue intentionally** to sync a private check-in linked to the event. On Android, open **Today → From Chrome** and tap **Sync now** to see the browser record. The dashboard and extension summary update after Android processes the event and sends a new encrypted snapshot. Android's **Settings → Demo mode → Remove sample account data** removes these marked browser events along with the account's Android sample history.

The extension must be signed in and approved as a device of the same account. Android's sample history does not appear automatically in a new browser session; the phone sends it in a snapshot after pairing and sync.
The browser pause asks **Take a break** or **Continue intentionally**. Android's timed cognitive challenges are not part of this browser flow.

## Configuration and checks

`wxt.config.ts` contains the public Chrome OAuth client ID and extension public key. The backend checks that the Google access token was issued to this client. Override `GOOGLE_CHROME_CLIENT_ID` if the Chrome OAuth client changes. A different published extension ID may need a corresponding OAuth client registration.

The default API base is `http://127.0.0.1:8080` for local development. Set `WXT_API_BASE_URL=https://your-api-host` for another environment. WXT uses that origin for the manifest host permission and the API client. Non-local HTTP URLs are rejected. The extension requests `identity`, `storage`, `alarms`, `tabs`, `idle`, `notifications`, and the selected API origin.

Run `npm run compile`, `npm test`, and `npm run build`. Backend pairing and relay integration tests run with `mvn -Dintegration=true test` when PostgreSQL is available. The live Google chooser, browser tracking, and Android approval have not been tested end to end on devices.

## Browser detection and delivery

After key confirmation, the background worker observes the active tab's hostname, window focus, and idle state. It never saves page paths, queries, titles, or content. Unknown sites start as safe. Known high-risk sites can produce `LONG_BROWSE` at 15 and 30 minutes. `BROWSER_SWITCHING` requires eight short switches across at least three risky sites in five minutes and a seven-day same-hour baseline. Idle time and unobserved gaps are excluded.

Events are first saved locally, then encrypted into the durable outbox. Failed uploads retry when the worker wakes. Android decrypts and validates each event, maps the hostname to a browser app in Room, and inserts it by stable event ID. An Android user override to **Fine** suppresses events for that site on the phone and, after encrypted settings sync, in Chrome detection. The server stores ciphertext and routing metadata only.

## Popup summary

Android computes the same weekly goal, urges, swaps, two-week trend, peak hours, and badge progress used by its Today dashboard. It sends a compact `DASHBOARD_SNAPSHOT` to each approved Chrome device through the encrypted relay after dashboard actions or Chrome approval, and during periodic sync. The payload contains summary counts, the goal name, recent swap names, and badge highlights; it contains no journal text, check-in answers, raw app visits, URLs, or page content. The server cannot read it.

Chrome stores incoming ciphertext and its cursor before acknowledging the server, decrypts and validates the snapshot, then caches the latest readable summary only in extension storage for offline viewing. The popup shows the last received time and an empty state until the first phone snapshot arrives. It requests a catch-up fetch when opened, and the background worker retries every minute. A phone that is offline cannot refresh the popup; its previous summary remains visible with the last-sync time. Sign-out clears the local summary and inbox.

## Badge catalogue

**View all badges and details** in the popup opens `badges.html` in an extension tab. The page shows the phone's full badge catalogue, grouped into choices worth celebrating and patterns worth noticing. Each badge shows its current count or discovery state; its detail view has the description, meaning, target progress, and discovery date. The page reads the same encrypted `DASHBOARD_SNAPSHOT` as the popup, so Android remains the only place that calculates unlocks. New pattern events and check-ins request a phone sync; periodic sync and a fetch when the badge page opens cover missed updates. Older snapshots without the full catalogue show a waiting state until Android sends a new one. The Android badge UI is unchanged.

## Quick choices

The popup can log **I resisted an urge** or a **completed swap** with an activity and 1–240 minutes. The action is saved locally first, then encrypted as a `PROGRESS_ACTION` with a stable action ID. The background worker retries sending it if Chrome closes or the network is unavailable. Android checks the sender and fields, records the action by that ID in Room, and returns an encrypted `ACTION_APPLIED` receipt. The popup distinguishes **Waiting to send**, **Queued for Android sync**, and **Confirmed by phone**. The queued state can include an encrypted envelope still in Chrome's retry outbox; it does not mean Android has applied it. Android's **Today → Sync now** requests an immediate catch-up. Dashboard counts and badge progress continue to come only from the phone's later snapshot, so a queued action never inflates them locally. Sign-out clears local action status.

## Browser check-ins and journal

The popup's **Quick check-in** records an activity context and mood using the same choices as Android. **Open your journal** launches `journal.html`, where Chrome can create a dated entry with a private toggle. Private is the default. Chrome keeps each new record in an account-scoped local queue, encrypts it as `REFLECTION_WRITE`, and retries delivery until Android receives it. The Journal page shows locally saved entries and check-ins immediately, including whether they have left Chrome. If one says **Saved in Chrome; not sent to Android**, use **Retry sending** to see a delivery error or retry immediately. Android validates the approved browser, inserts by stable record ID into Room, and returns an encrypted `REFLECTION_APPLIED` receipt. Replays cannot replace edits made later on Android.

Android sends a separate encrypted `REFLECTION_SNAPSHOT` with the latest ten journal entries and twenty check-ins. Long entries show the first 2,000 characters with a prompt to read the rest on Android. The extension stores this readable view only in trusted extension storage for offline viewing and clears it on sign-out. The server sees ciphertext and routing metadata only. Chrome creates new entries; editing the full history stays on Android. Open Android while online to process pending writes and refresh the browser view; periodic sync covers missed signals.

## Phone settings and browser site classes

**View phone settings and site classes** in the popup or connection page opens the read-only `settings.html` page. Android sends bedtime, work hours, personal goal, and observed browser site classes as an encrypted `SETTINGS_SNAPSHOT`. The page shows built-in browser guesses for sites the phone has not seen, and marks choices changed on Android. Changes are made on Android under **Settings → Sleep and work**, **Settings → Apps to watch**, or the Today goal editor; a successful edit requests another phone sync.

Chrome validates the snapshot and uses phone site classes in pattern detection. A **Fine** choice on Android suppresses future Chrome events for that site and its subdomains after the update arrives. A **Compulsive** or **Sometimes** choice replaces Chrome's built-in guess. Until the first update, Chrome uses its bundled site classes. The encrypted update includes up to 500 observed sites, prioritizing user choices; the page indicates when the phone has more. Sign-out clears the local settings cache. The server stores only ciphertext.

## Gentle browser pauses

Android includes an explicit browser prompt policy in the encrypted settings update. Chrome shows a local notification only for an active pattern that the phone policy allows: the first 15-minute high-risk browsing event or an eligible switching event. A later 30-minute browsing event is still recorded but does not produce a second prompt under the current phone policy. The notification offers **Continue intentionally** and **Take a break**; opening it shows a calm pause page. A break opens that page automatically. No site is blocked and no page content is read or injected.

An explicit choice is saved locally, then encrypted as a private browser pause check-in for Android Room. Android links it to the matching PatternEvent when that event has arrived, and returns an encrypted confirmation. The choice appears in Android's journal history. Dismissing a notification records no answer. Chrome keeps the local pending choice until it can sync, and clears pause data and notifications on sign-out. Phone site classes, the prompt policy, and Android's PatternEvent history remain authoritative.

## Swaps page

**See swap ideas and phone-confirmed history** in the popup opens `swaps.html`. Android sends an encrypted `SWAPS_SNAPSHOT` with its quick swap catalogue and completion counts, the most completed quick swap as a suggestion, the personal goal, and the latest 30 timed activities. The page labels quick completions separately because they are counts; timed activities are the records that contribute to reclaimed time and badges. Android keeps the full history and recomputes the suggestion. Completing a quick swap on Android requests a fresh sync.

Chrome can log a timed activity from this page through the existing encrypted `PROGRESS_ACTION` queue. It appears as pending until Android confirms it; the phone-confirmed history updates only after Android sends a new snapshot. The server sees ciphertext and routing metadata, and sign-out clears the local Swaps snapshot.
