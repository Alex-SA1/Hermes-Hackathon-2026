# Clementine: Master Context

> Blockers stop the scroll. We find out why it started.

Working name: **Clementine** (nickname "Clem"). Hermes is the hackathon, not the app. Note: a hypnotherapy app named Clementine already exists, so check the name before committing.

---

## 1. Product in one paragraph

An Android-first digital wellbeing app for young people under 30. It prevents problems instead of treating them. It detects compulsive phone-use patterns, adds friction only when use looks compulsive, asks *why*, and helps users understand the source of the problem (e.g. "why do I open Instagram so often?"). The result is a dashboard, badges, a private journal, an AI coach and a therapist report. A Chrome extension follows as a port.

---

## 2. Positioning and differentiators

- **Privacy is the core promise from day one.** No selling data, no analytics resale, no targeted ads. The user owns and manages their data. **Local-first:** data is stored and processed on the user's own devices; our servers only sign users in and relay end-to-end encrypted data they cannot read. People won't fix their issues with an app that sells those issues to the highest bidder.
- **We fix the source.** Competitors block or redirect in the moment. We detect patterns over time and explain triggers.
- **Pattern detection:** loops, late night, app switching, substitution, workaholism, money apps.
- **Therapist report:** no competitor has it.
- **Android-first:** the main "Nudge" competitors are iOS-only.
- **AI coach:** already knows the user's stats and history, so nothing needs to be sent manually.

Competitors: "Nudge: Focus in Real Life" and "Nudge: Focus & App Blocker" (iOS), plus Opal, one sec and StayFree.

---

## 3. Team decisions

- Depth over breadth. No scope explosion, no bloat.
- The presentation and business pitch matter most. Technical points are told in plain language.
- No social features. Just the user and the app. Logging is for information only.
- No points/XP system (yet).
- Friction is never always-on, only when use is compulsive. Block only in very bad cases, and always warn first.
- Internal severity score is never shown as a %.
- Fixed bedtime and work hours are set by the user.
- Local-first. Data lives on the user's devices. The phone is the main dashboard and the source of truth. The Chrome extension sends encrypted events to the phone through our relay and shows a small view.
- Demo: seeded fake history plus a demo mode.
- No arbitrary thresholds. Every threshold must be backed by a citable study (research in progress).
- UI follows Material Design 3, with an orange palette.

---

## 4. Business

- Target: young people under 30. Prevent, don't treat.
- Canvas (Miro template ready): target audience, how we sell, what we solve, how we differ, simple non-technical terms, how we make money.
- Money is required: we must explain how a buyer would profit if they bought the app tomorrow.
- Freemium: AI coach as the paid tier.

---

## 5. AI coach

- Tells users what is wrong and guides them toward better patterns.
- **Suggests** changes to app settings. One easy tap applies them, with a before/after preview of what changes.
- ⚠️ **Open decision:** a small on-device model (fully local, but heavy on a phone) or a company-hosted model ("processed, never stored", the one exception to local-first). Pick one before the pitch.

---

## 6. Warning ladder (before a block)

1. Friction tasks
2. Heads-up notification about the worsening pattern
3. Red visual meter with a 2-minute countdown
4. 15-minute block

---

## 7. Architecture (summary)

- **Local-first.** Data is stored and processed on the device. **Android** (Kotlin, Compose, M3, Room, DataStore, WorkManager, UsageStatsManager) is the source of truth: Room holds all user data, and detection, friction, dashboard, badges and the therapist report all run on the phone.
- **Spring Boot backend** (Java 21, PostgreSQL, Flyway) is only auth, the device list, and an **end-to-end encrypted relay**. It stores no readable user data and cannot decrypt what it relays. FCM and STOMP/WebSocket only signal that something is waiting.
- **Chrome extension** (WXT, React, TS) encrypts its events and sends them to the phone through the relay.
- Relay: a device encrypts a payload, uploads it with a unique ID, the relay queues it for the user's other devices and signals them, each device fetches, decrypts and acknowledges it, then the relay deletes it.
- Known trade-offs: a lost phone loses history unless we add an encrypted backup; devices must exchange keys when paired; the AI coach's hosting is still open (§5).
- **Shared object:** every feature reads `PatternEvent {app, pattern, time, severity}` plus check-in answers. Badges and stats use the same events.
- Full docs: repo `ARCHITECTURE.md` and `TECHNOLOGY-STACK.md` (github.com/Alex-SA1/Hermes-Hackathon-2026).

---

## 8. Way of working

- Feature-driven. Each feature is built end to end on Android (Room + on-device logic). The backend only changes for auth and the relay. Chrome comes last as a port.
- One coder builds the foundation (auth, relay, encryption, Room) with AI. Features plug in after that.
- Not blind vibe coding: everyone must understand the code. Non-technical members use guided chats to learn which code does what.
- Tasks are not assigned by name. Anyone can pick up a feature.

---

## 9. Task list


Each feature lives on Android (Room, on-device logic); the backend is only auth + encrypted relay. ⭐ = on the demo path, build first within its wave.

### Wave 0: Foundation (blocks everything)
- [ ] Server schema (Flyway): User, Device, encrypted relay queue only
- [ ] Auth: register/login, JWT
- [ ] Relay: encrypted envelope upload with unique ID, fetch + acknowledge, WebSocket/FCM signal
- [ ] Client-side encryption: per-user keys in Android Keystore, key exchange when pairing a device
- [ ] Android shell: navigation, M3 orange theme, Room, repositories
- [ ] Room schema = source of truth: AppClass, PatternEvent `{app, pattern, time, severity}`, CheckIn, JournalEntry, Settings
- [ ] ⭐ Demo mode: seeded 2-week fake history + "trigger pattern" button

### Wave 1: Detection (runs on the phone; everything reads its events)
- [ ] Usage Access onboarding screen
- [ ] Always-on UsageStats collector service
- [ ] App risk classes (high / medium / safe) + manual "mark as compulsive"
- [ ] User settings: bedtime, work hours
- [ ] ⭐ Rules → PatternEvent (7-day personal baseline first; sources in the research doc "Clementine evidence base"):
  - [ ] Check-and-close: 5+ opens under 30s of the same non-safe app within 30 min, and at least 2x the user's own median for that hour; ignore opens under 2s. *(Oulasvirta 2012: checks last under 30s; Hartanto 2023: checking frequency predicts cognitive failures. 5-in-30 count is a design choice)*
  - [ ] Long scroll (new): nudge after 15 min continuous on a HIGH app; warning step at 30 min. *(Rixen 2023: 10+ min sessions ~89% scrolling; Meinhardt CHI 2025: nudge at 15 min; Tran CHI 2019: ~30 min ends sessions)*
  - [ ] Wake-up feed check (new): HIGH app opened within 5 min of the first unlock after 4h+ of inactivity. *(Haug 2015: waiting 31–60 min after waking, OR 0.25 for smartphone addiction)*
  - [ ] Late night: 10+ min or 3+ opens after bedtime; plus a gentle nudge after 10 min on HIGH/MEDIUM/MONEY apps in the hour before bedtime. Ignore alarm, clock, calls, music, meditation and opens under 30s. *(Hjetland 2025: each hour in bed on screens, insomnia OR 1.59; Zhong 2025 JAMA Netw Open: screens in the hour before bed, poor sleep PR 1.33)*
  - [ ] App switching: 8+ switches within 5 min across 3+ HIGH/MEDIUM apps, median stay 30s or less, and 1.5x the user's baseline; severity 1 only; ignore launcher, keyboard, system UI, maps, authenticator, banking. *(Mark: screen focus ~47s; Yeykelis 2014: switches every ~19s, so fast switching alone is normal. Weak evidence, design choice)*
  - [ ] Substitution: a HIGH/MONEY app drops under 20% of its 7-day average (or is uninstalled) and a same-class app gains 50%+ of its old daily time within 7 days. *(Allcott et al. 2020 election study: all time freed from Instagram moved to other apps. 20%/50% are design choices)*
  - [ ] Work after hours (tag "workaholism"): 3+ separate work-app sessions spread over 60+ min outside work hours, or any work-app use in the hour before bedtime; never flag one session of up to 25 min right after work ends. *(Kühner 2023 meta-analysis: after-hours work vs detachment ρ = −0.38; Chen & Karahanna 2018: task-closing sessions help)*
  - [ ] Money apps (stocks, crypto, gambling): any use between bedtime and 06:00 = severity 2, 01:00–05:00 = severity 3; reopening within 15 min of closing, 3+ times a day; weekly opens at 1.5x the previous week; 10+ opens/day only as severity 1. *(UK Gambling Commission harm indicators; Auer & Griffiths 2022: 1–5 am sessions predict re-depositing)*
  - [ ] Messaging (MEDIUM): 2h+/day or 1.5x the user's own median for 3 days (pending decision); check-and-close at 8+ sessions under 30s within 30 min. *(Montag 2015: logged WhatsApp use averages 32 min/day, so 4h almost never fires)*
- [ ] Severity score (internal only, never shown as %)

### Wave 2: In parallel (each reads PatternEvent only)

### Friction + warnings
- [ ] ⭐ Intention gate: "Why are you opening this?"
- [ ] Challenge pool, rotated: quote typing, arrow opposite, colour word, mini maths, pattern memory
- [ ] Breathing waiting room, +30s each unlock
- [ ] Custom pause screen: own photo + message
- [ ] ⭐ Warning ladder: notification → red meter + 2-min countdown → 15-min block
- [ ] "Display over other apps" permission flow

### Nudges + check-ins
- [ ] ⭐ Friendly notification on pattern detected
- [ ] Check-in: alone / friends / work / hobby + mood
- [ ] Swap suggestion = the swap you completed most often

### Dashboard
- [ ] ⭐ Time reclaimed → goal ("enough for 3 guitar sessions")
- [ ] Urges resisted count
- [ ] High-risk app trend, 2-week mini graph
- [ ] Peak compulsive hours
- [ ] Habit swaps logged

### Badges
- [ ] Predefined badge catalogue (good + bad, e.g. "The Boomerang")
- [ ] ⭐ Badge unlock + detail screen with explanation
- [ ] Daily/weekly records ("fewest Instagram checks this week")

### Reflection
- [ ] Daily journal + private flag
- [ ] History of check-in / friction answers
- [ ] Recovery mode copy (no shame)

### Wave 3
### AI coach (freemium)
- [ ] Chat screen with access to stats, patterns, check-ins
- [ ] ⭐ Suggested change card → one-tap apply with before/after preview
- [ ] Model hosting (open decision, §5): small on-device model, or relay to a company-hosted model that processes and never stores

### Therapist report
- [ ] ⭐ "Since last session" summary: episodes, urges resisted, trend
- [ ] Patterns linked to check-in context
- [ ] Notable days timeline
- [ ] Custom date range, private entries filtered, clean export, generated and exported on the device

### Wave 4: Chrome extension (mandatory, last)
- [ ] Port tracking: tab/focus/idle → encrypted events sent to the phone through the relay
- [ ] Popup: at-a-glance stats
- [ ] Port whichever friction screens work in the browser

### Later (not building)
Pomodoro/focus mode · YouTube thumbnail overlay · habits/sleep/water · points/XP · local LLM premium tier

---

## 10. Open items

- [ ] Decide AI hosting: small on-device model vs company-hosted "processed, never stored"
- [ ] Confirm the name "Clementine"
- [ ] Remove "points" from ARCHITECTURE.md (deferred)
- [ ] Fill in the business canvas
- [ ] Build the animated slide deck
