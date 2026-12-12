# Handoff: Track E (therapist report + AI coach)

Written 2026-12-12. Branch `feat/reports-coach`, claimed by IORosuOI in [issue #4](https://github.com/Alex-SA1/Hermes-Hackathon-2026/issues/4).

## Presentation build

- **Therapist report.** Open Settings → Therapist report. Set the last session date or choose another range, pick the journal entries to include, and preview or share the PDF.
- **Coach demo.** Enable sample data in Settings → Demo mode, then open Settings → Coach demo. Pick a question to show a scripted reply. The bedtime suggestion compares 11:30 PM with 11:00 PM. Apply changes the sample value in this conversation.
- The presentation mock uses scripted replies and screen state. The production coach and its model-hosting decision are outside this demo.

The notes below record the original handoff before the presentation build.

## Start here (for the agent picking this up)

1. `git fetch && git switch feat/reports-coach`
2. Read `CLAUDE.md`, then this file. Give a short plan and wait for a yes.
3. Check `git log origin/main` and `gh pr list`: tracks C and D may have landed since.
4. Start at "Left to do", item 1.

## Done

One WIP commit. It compiled and the existing unit tests passed. **The new report code has no tests and has never run on a device.**

Under `android-client/app/src/main/java/com/example/android_client/`:

| File | What it does |
|---|---|
| `report/TherapistReport.kt` | `buildReport`: builds the report, dropping private items first |
| `report/ReportText.kt` | Turns the report into printable lines |
| `report/ReportPdf.kt` | `writeReportPdf` and `renderPage` (for the preview) |
| `report/ReportViewModel.kt` | Range and section choices, preview state, last session date |
| `report/Wording.kt` | Plain-language names for pattern and context codes |
| `core/AccountPreferences.kt` | Stores the last session date per account |

Also: a FileProvider (`res/xml/shared_files.xml`, manifest), backup rules, and two private answers in the demo data.

## Left to do

1. Report builder and preview screens (`DESIGN-GUIDELINES.md` 4.11), PDF share, routes, a Settings row. No link sharing: it needs a server.
2. Picking journal entries, and setting the last session date.
3. Coach in a new `coach/` package: chat, plus a suggestion card with one-tap apply and a before/after preview. **Model hosting is undecided**, so there is no real AI model yet: ask the team, or use on-device rules and say so.
4. Unit tests, device tests, a Maestro flow, docs, then a PR into `main`.

## Watch out

- Track E adds no database table. Expect navigation conflicts with C (`feat/track-c`) and D (`feat/d-nudges`).
- C and D each made their own database version 2; `main` already uses 2. The first to merge takes 3, the next 4.
- C (`ProgressAction`) and D (`SwapCompletion`) both store habit swaps. Their owners need to pick one.
- The release build fails a lint check already on `main`. Debug builds are fine.
- `google-services.json` is missing, so push does not work. `.env` files and Google files are not in git; get them from the team. Each builder needs their SHA-1 registered in Google Cloud.

## Separate, paused: encrypted relay

Branch `feat/relay-encryption` (WIP). Backend and Android are written and their tests passed. Missing: a phone-and-server check together, docs, and device pairing (key exchange). It branched before detection (#21) merged, so update it from `main` first.
