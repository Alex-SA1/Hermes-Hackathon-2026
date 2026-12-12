# ClemenTime (Clem) — UI/UX Design Guidelines

## 1. Purpose and implementation contract

ClemenTime helps users recognize compulsive digital habits and reclaim time for personally meaningful activities. It is a supportive companion, not a punitive app blocker. These guidelines translate the supplied Android mockups into implementation context for Codex.

- Follow Material Design 3 (M3), using the visual language below rather than default purple Material styling.
- Preserve the screen hierarchy, interaction patterns, terminology and tone of the mockups.
- Build reusable themed components; do not hardcode screenshot dimensions, sample statistics, app names or dates.
- Use real application state for metrics, timers, permissions, progress and selection. Seeded values belong only in demo mode.
- Keep existing architecture and business logic intact unless explicitly asked to change them. These guidelines describe presentation and UX, not a replacement architecture.

## 2. Design system

### Color

The authoritative primary color is `#A04100` (clementine orange seed). Other hex values below are approximate implementation starting points inferred from the mockups, not an official exported palette. Centralize them in the theme and validate contrast.

| Role | Color | Suggested token |
|---|---|---|
| Primary / main action | `#A04100` | primary |
| On primary | `#FFFFFF` | onPrimary |
| Main background | `#FDF6F2` | background |
| Soft card surface | `#FDEFE8` | surfaceContainer |
| Selected chip / peach card | `#FFD8C9` | primaryContainer |
| Decorative orange | `#FFB38A` | accentOrange |
| Positive / swaps / insights | `#ADEDDC` | tertiaryContainer |
| Warning / money | `#FFE08A` | warningContainer |
| High risk / final warning | `#FFDAD6` | errorContainer |
| Strong error action | `#BA1A1A` | error |
| Main text | `#241A14` | onSurface |
| Secondary text | `#59463C` | onSurfaceVariant |
| Outline | `#A58F84` | outline |
| Inactive progress | `#EDDDD5` | progressTrack |
| Pause background | `#351300` | pauseBackground |

Use warm off-white backgrounds, peach surfaces and dark brown text. Mint is reserved for constructive alternatives and insights. Avoid excessive saturated orange, gradients, heavy shadows and unrelated accent colors. Do not rely on color alone to convey status.

### Typography and iconography

- Font: **Roboto Flex**. Icons: **Material Symbols Rounded**. Use consistent icon weight and filled variants for selected navigation items where appropriate.
- Use M3 typography roles. Suggested sizes: screen title 24–28sp, card title 16–18sp, body 14–16sp, supporting text 12–14sp, metric display 48–64sp, buttons 14sp medium. These sizes are inferred, not measured specifications.
- Large bold numerals are the visual focal point of reclaimed-time cards and countdowns. Keep supporting text subordinate and readable.
- Use sentence case; reserve uppercase for small section labels and recap metadata.

### Layout and components

- Suggested spacing scale: 4, 8, 12, 16, 24, 32dp. Typical screen padding 16–24dp; cards 16dp internal padding; gaps 8–16dp.
- Use generous rounded cards (approximately 20–28dp), rounded tiles, pill buttons, segmented controls, outlined chips and M3 switches. Selected chips use peach fill and optionally a checkmark; primary selections may use dark orange with white content.
- Prefer flat tonal surfaces over borders and elevation; outlined controls use subtle warm outlines. Use elevation sparingly, e.g. the floating hobby action.
- Primary actions: dark orange fill, white text. Secondary actions: peach or off-white fill, orange text. Tertiary actions: text buttons.
- Respect system bars, safe areas, keyboard insets, font scaling and scrolling. Keep bottom actions accessible. Use at least 48dp touch targets; support screen readers and meaningful content descriptions.
- Do not reproduce the phone frames, black bezels, mock background boards or explanatory annotations as application UI.

### Global navigation

Four persistent bottom destinations: **Today**, **Swaps**, **Journal**, **Badges**. Use icon plus label, with a peach pill behind the active icon. Preserve navigation state. Settings is accessed via the Today gear. Detail screens, onboarding, full-screen challenges, pause screens and report preview use their own navigation and generally omit the bottom bar.

## 3. Product-wide UX rules (mandatory)

- Casual, friendly, empathetic, never shaming. Address the user directly; acknowledge intentional usage as valid.
- No percentages or scores anywhere in the user-facing UI. Express progress as time won back, counts, streaks and segmented meters (three segments for escalation; count-based segments for badge/swap progress as illustrated).
- No points, XP, leaderboards or social features.
- Never frame a slip as failure. Celebrate recovery, not perfect abstinence.
- Escalation must be predictable: orange nudge → yellow W1 → red W2 → deep brown or personalized photo pause. A pause is rare and only follows two warnings.
- Privacy promise: no data selling, no targeted ads. Private notes never enter therapist reports. User controls what is shared. Do not claim on-device-only processing if the actual architecture does not guarantee it; resolve any conflict before shipping copy.
- Use human-readable durations (`3h 20m`, `15 min`), not abstract scores. Show honest empty states instead of fabricated metrics.

## 4. Screen specifications

### 4.1 Onboarding

| Screen | Required layout and behavior |
|---|---|
| Welcome | Large clementine illustration on a peach rounded tile; “Hey, I'm Clem.”; short explanation; chips for stays on your phone, no ads, no shame; bottom “Let's go” and “How does it work?” actions. |
| Your goal | Back arrow and segmented step indicator; ask what the user would do with an extra hour a day; editable goal field; preset chips (learn guitar, read more, sleep earlier, see friends, move more, study, make things); Back/Next. |
| Sleep and work | Editable bedtime/wake time tiles; weekday toggles; work start/end tiles. Default schedule described in mockup: 23:00–07:00, Mon–Fri 09:00–18:00; screenshot shows edited bedtime 23:30. |
| Permissions | Rows for usage access, notifications, display over other apps, and keep running/battery optimization. Show actual status and Allow actions. Mint privacy promise card; Finish setup. |

### 4.2 Today dashboard

Top: date, time-appropriate greeting, settings gear. Large peach hero card with decorative orange shape, weekly reclaimed time, relatable goal-based equivalent, goal row and Start action. Two side-by-side cards: urges resisted (peach) and swaps tried (mint), with contextual supporting counts. Comparison card shows per-app time difference versus usual (last two weeks in mockup), direction arrows and context such as late-night use. Floating mint “Log a hobby” action.

Scrolled section: “This week”; tricky-hours heatmap with seven day rows and three-hour columns (00–21), calm-to-loopy warm color scale and textual summary. Apps to keep an eye on: app icon/name, detected pattern and risk label. “Try tonight instead” offers actionable swap chips. Keep bottom navigation visible.

### 4.3 L0 nudge and reflection

- **Nudge:** heads-up notification while target app remains open; identify the detected pattern (e.g. third loop in 20 minutes); one-tap answers “Just bored”, “I'll stop”, “This was fine”. Always offer a way to mark usage as fine. Tap notification body to open check-in.
- **Quick check-in:** rounded bottom sheet over dimmed target app. Context chips (Alone, Friends, Work, Hobby); five mood choices (Awful, Meh, Okay, Good, Great); multi-select reasons (Bored, Stressed, Avoiding something, Habit, Actually wanted to); optional note. All answers optional. Actions: return to target app or close/leave it.
- **Random mood check:** occasional M3 dialog independent of app usage, five mood options, “Not now” and “Save”. Do not force a response.

### 4.4 Intention gate and L1 waiting room

- **Intention gate:** bottom sheet before opening a risky app. Ask why (reply to a message, watch one thing, just bored, not sure) and intended duration (5/10/15 min). “Never mind” or “Open for [duration]”. Remind the user of their stated intention if they drift.
- **L1 breathing waiting room:** full-screen light surface, mint challenge label, target app name, large circular countdown and breathing instruction. Waiting time grows by 30 seconds with each unlock that day and resets tomorrow (third unlock = 1:30 in mockup). Explain progression using duration-labeled segments. Always offer Close [app]; enable Continue when timer completes.

### 4.5 L2 cognitive challenges

Shared layout: mint challenge label, round/question count, clear instruction, large interactive task area, progress where relevant, persistent bottom action to abandon the target app. Rotate tasks to avoid automatic completion.

| Challenge | Interaction |
|---|---|
| Opposite arrow | Display a direction arrow on dark rounded tile; choose opposite direction from four directional buttons. |
| Colour, not word | Stroop task: select ink color, ignoring displayed word; four color-labeled choices. |
| Small maths | One arithmetic expression, large numeric keypad, delete and confirm controls. Especially suitable for Money apps. |
| Pattern memory | 4×4 grid; show lit cells for 3 seconds, then hide and ask user to reproduce pattern. Show countdown/progress. |
| Short questionnaire | Ask whether opening was planned, perceived control (slider from autopilot to fully in control), and preferred alternative activity. Answers feed reflection history. |

Do not invent punitive failure behavior. Exact challenge selection, round counts and retry rules belong to business logic; examples show one or three rounds.

### 4.6 Escalation and pause

- **W1 warning:** amber heads-up notification, two of three segments filled, explicit next consequence, Close [app] and Got it. Example: loop 3 of 5.
- **W2 final warning:** red/pink notification, full three-segment meter, explicit next-loop 15-minute pause, “Wind down now” and “Keep going”. Example: loop 4 of 5.
- **15-minute pause:** rare full-screen deep-brown intervention; identify paused app; large circular countdown; gentle breathing cue; suggested swap with prior helpfulness; Start a swap; accessible emergency exit (longer questions). Tone: “Just a pause, not a punishment.”
- **Personalized pause:** user-selected photo and note to future self replace standard visual focus. Preserve paused-app status, remaining time, Start a swap and emergency exit.

The five-loop sequence is an illustrated example, not a universal detection threshold. The mockups do not define the emergency questionnaire or OS enforcement mechanism. Do not represent an app as forcibly terminated if the platform only supports leaving or covering it.

### 4.7 Swaps and hobby logging

- Swaps screen: history icon; segmented tabs “For right now” / “What works for me”; context explanation (time, mood, situation); recommendation cards with activity icon, title, duration, linked goal or replaced app, helpfulness counts (e.g. helped 4 of 5 times), segmented progress and Start button. Untried suggestions explicitly say “Not tried yet”. Floating mint Log a hobby action.
- Hobby logging: full-screen dialog, Close/Save, selectable 2×3 activity grid (Guitar, Reading, Exercise, Drawing, Cooking, Board game), large duration value and slider, optional replaced-app selector, encouraging badge progress card. Saved logs contribute to relevant time and badge metrics according to business logic; avoid double counting.

### 4.8 Journal

- Reflection history: title, search and calendar actions; tabs Check-ins, Journal, Private notes. Mint pattern insight card with actionable suggestion. Chronological groups (Tonight, Yesterday, dates), app icon/name, time, reason/note, mood, context and outcome (closed it, waited then kept going, marked as fine).
- Daily journal: date header, Done action, five overall mood choices, one gentle prompt card, multiline free-text editor. Keep private switch enabled by default; clearly explain that private entries are never included in therapist reports.
- Private notes must remain distinct from shareable entries. Search and date filtering must respect the same privacy boundaries as the journal itself.

### 4.9 Badges and recaps

- Badges: current streak hero at top; three-column grid of expressive badge shapes. Earned badges use filled yellow/peach/mint; locked badges use muted outlines and count-based progress segments. No XP.
- Examples: The Boomerang (came back, left again), Ten no's (10 urges resisted), Night owl tamed (3 nights without late loops; gold progression shown at 7 nights), Swap master (5 hobby logs), Calm Monday (no loops all day), Honest (5 reflections).
- Two-sided badge detail: large icon, title, earned date; Side A — The slip describes return to the habit neutrally; Side B — The bounce celebrates recovery (e.g. left in 40 seconds). Flip card action, back and overflow menu. Do not infer universal award thresholds from example copy.
- Weekly recap (Sunday): swipeable story-style peach screen, page indicator, large reclaimed-time metric, time spent on goal activity, 2×2 tiles for urges skipped, swaps tried, calmest day and trickiest hours, new badge link. Bottom actions Save to journal and Plan next week. Daily recap is a smaller card.

### 4.10 Settings and risk classes

Settings groups: You (Goal, Sleep and work); Nudges (App risk classes, Nudges per day, Challenges, Pause screen); Privacy and data (Our promise, On-device AI Premium marked Soon, Demo mode). All onboarding preferences remain editable. Nudge settings example: up to five per day, one per app per hour. Demo mode uses seeded week and lower thresholds. Do not present future AI as implemented.

Risk class screen: back/help, search field, horizontal filter chips, app list with icon, name, reason and editable class selector. User overrides always win. Show confirmation snackbar with Undo after change.

| Risk class | Visual treatment | Behavioral meaning |
|---|---|---|
| High | Error red / pink | Infinite feeds or user-marked compulsive apps |
| Money | Yellow | Evaluate opens rather than minutes |
| Medium | Tertiary mint | Higher threshold before nudge |
| Work | Secondary peach | Flag outside configured work hours |
| Safe | Neutral | Never flagged |

### 4.11 Therapist report

Report builder: date presets Since last session / Custom / All, date-range picker, section switches for patterns and times of day, trends, check-in answers, journal excerpts. Journal excerpts require explicit selection via Pick entries. Private notes are locked out, not a toggle. Actions Share link and Preview PDF.

Preview: document on neutral warm background; close and download actions. Report includes date range, short summary, weekly high-risk app hours chart, top patterns with counts and selected reflections. Footer includes pagination and privacy statement. Bottom actions Link (14 days) and Share PDF. Generate PDF on device as specified in mockup; link sharing requires a separately defined secure expiry/access mechanism. Never include private content in the report payload, PDF or shared link.

## 5. Reusable implementation components

Recommended component boundaries (names are illustrative, not mandated APIs): `ClemTheme`, `ClemScaffold`, `ClemBottomNavigation`, `TonalCard`, `PrimaryButton`, `SelectionChip`, `SegmentedSelector`, `SegmentedProgress`, `MoodSelector`, `AppRiskLabel`, `AppListRow`, `MetricCard`, `ReclaimedTimeHero`, `LoopHeatmap`, `SwapCard`, `BadgeTile`, `CountdownRing`, `InterventionSheet`, `ChallengeScaffold`, `PrivacyNotice`.

Use state-driven variants for selected/unselected, enabled/disabled, earned/locked, loading, empty and error states. Timers must remain consistent across lifecycle changes; respect system notification and overlay permissions. Use native platform components where possible, and adapt rather than promise identical system-level interactions on unsupported platforms.

## 6. Review checklist for Codex

- [ ] M3 theme uses clementine primary, Roboto Flex and rounded Material icons consistently.
- [ ] Screen hierarchy and navigation match the mockups; no mock device frames or annotation text.
- [ ] Warm tonal surfaces, rounded components and consistent spacing; readable contrast and accessible controls.
- [ ] No user-facing percentages, scores, XP or social mechanics.
- [ ] Reclaimed time, counts, progress and timers are derived from actual state outside demo mode.
- [ ] Nudges are nonjudgmental; intentional use can be marked fine; pause follows warnings and has emergency exit.
- [ ] Risk colors and escalation colors are consistent, with textual status labels.
- [ ] Private content excluded from every report/export path; sharing requires explicit selection.
- [ ] No unsupported claims about privacy, permissions, app termination or premium features.

## 7. Source boundaries and unresolved details

Source: supplied 12 design images (screen mockups and design rules). Exact primary color, font, icon family, tone, risk palette semantics and prohibition on scores/percentages are explicit design rules. Other hex values, dp/sp sizes, component names and accessibility/state-handling recommendations are implementation guidance inferred from the visual references. Exact detection thresholds, reclaimed-time formula, badge rules beyond illustrated examples, challenge retry policy, emergency exit flow, report-link infrastructure and dark-mode palette are not fully specified. Resolve these against the existing product requirements rather than inventing behavior. The local-only privacy promise must be reconciled with any backend or synchronization architecture. These mockups are Android-oriented; browser extension layouts are not specified here.
