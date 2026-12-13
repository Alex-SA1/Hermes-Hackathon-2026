# Detection

Detection runs on the phone and turns app use into `PatternEvent`s. Other features only read those events. Code: `android-client/app/src/main/java/com/example/android_client/detection`.

## How it works

1. `UsageCollectorService` runs while the user is in other apps. Android requires a permanent notification for that. Every 15 seconds, if the screen is on, it asks `UsageCollector` to look.
2. `UsageCollector` reads what Android reports (screen opened, screen left, locked) and `buildVisits` turns it into visits: which app, from when to when. Visits go into the `app_sessions` table.
3. Each rule gets a `Usage` object with the visits, app classes, settings and recent events, and returns the events it found. A rule is a plain function, so it can be tested without a phone.
4. New events are saved. An episode always gets the same ID, so looking again never records it twice.

The service needs a signed-in user and usage access. It starts when the app opens, after a restart and after an update, and stops after sign-out.

**What we store:** app names and times, for 15 days. Never what was on screen. Nothing is sent to the server. On the first run we also read the few days Android still remembers.

## Rules (version 1)

Opens under 2 seconds never count. "Risky" means high or medium. Sources are in [master-prompt.md](master-prompt.md).

| Pattern | Fires when | Severity | Repeats |
|---|---|---|---|
| `CHECK_AND_CLOSE` | 5 opens under 30 s of one risky app within 30 min, and at least 2x the user's usual for that hour | 1, then 2 and 3 for repeats the same day | After 5 new checks |
| `LONG_SCROLL` | 15 min without a break in a high-risk app; again at 30 min | 1, then 2 | Once per stage per visit |
| `WAKE_UP_CHECK` | High-risk app within 5 min of the first unlock after 4 h without the phone | 1 | Once per wake-up |
| `LATE_NIGHT` | After bedtime: 10 min or 3 opens of risky apps. In the hour before: 10 min | 2 after, 1 before | Once per night each |
| `APP_SWITCHING` | 8 switches within 5 min across 3 risky apps, median stay 30 s or less, and 1.5x usual | 1 | After 8 new switches |
| `WORK_AFTER_HOURS` | 3 visits to work apps over 60 min in free time, or any in the hour before bedtime. One visit of up to 25 min right after work is fine | 1 | Once per day |
| `MONEY_APP` | Use at night; or 3 returns within 15 min in a day; or 1.5x last week's opens; or 10 opens in a day | 3 from 01:00 to 05:00, 2 at other night hours and for returns, otherwise 1 | Once per day per sign, weekly for the rise |

"Usual" is the median of the same clock hour on the last 7 days. `CHECK_AND_CLOSE` and `APP_SWITCHING` need that week first, so they stay quiet until then. Night runs from the user's bedtime to 06:00. Without a bedtime or work hours, the rules that need them do nothing.

## Browser detection

The Chrome extension observes the active tab's hostname, focused window, and idle state. It does not collect paths, queries, titles, page content, or keystrokes. Unknown sites start as safe. The browser has separate `LONG_BROWSE` (15 and 30 minutes on a known high-risk site) and `BROWSER_SWITCHING` (8 short switches across 3 risky sites in 5 minutes, at least 1.5 times the seven-day same-hour baseline) rules. Gaps longer than 90 seconds do not count as continuous browsing. Chrome encrypts each resulting `PATTERN_EVENT`; Android validates it and merges it into Room by stable event ID. A user-selected Android Safe class suppresses imported events for that hostname. See [chrome-extension/README.md](../chrome-extension/README.md).

## Our own choices

These have no study behind them. Say so if asked.

- Severity levels, except where master-prompt.md sets them. Severity is internal and never shown.
- Unlisted social, video, game and news apps start as medium. Every other unknown app starts as safe, so we never nag without a reason.
- "Usual" for app switching means the busiest 5 minutes of that hour.

## Not built yet

- **Messaging** (undecided) and **substitution** (not in the Track A list). Both need a new code in `PatternCodes`, which is part of the shared contract.
- A bedtime during the day, for night-shift workers: the night would last until 06:00 the next morning.
