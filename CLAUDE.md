# ClemenTime (Hermes Hackathon 2026)

@docs/master-prompt.md

`docs/master-prompt.md` is the team's shared product context. Repo docs: [ARCHITECTURE.md](docs/ARCHITECTURE.md), [TECHNOLOGY-STACK.md](docs/TECHNOLOGY-STACK.md), [DATA-MODEL.md](docs/DATA-MODEL.md), [DESIGN-GUIDELINES.md](docs/DESIGN-GUIDELINES.md), [DETECTION.md](docs/DETECTION.md).

## How we build

- **Feature-driven.** Each feature is built end to end on Android (Room and on-device logic); the backend changes only for sign-in, devices, the relay and the AI coach. The Chrome extension is a port.
- **Low coupling, high cohesion.** Each feature owns its API, logic and persistence. Features talk through application APIs or events, never through each other's repositories or entities.
- **Material Design 3** on Android, orange palette, per docs/DESIGN-GUIDELINES.md.
- **No bloat.** Build what the task asks. No speculative abstractions, no extra libraries without a reason.
- **Feature branches.** Work on a branch per feature (`feat/<name>`), open a PR, and squash-merge into `main`. `main` only accepts changes through PRs.
- **No arbitrary thresholds.** Detection numbers come from the research in docs/master-prompt.md.

## We must understand the code

This is not blind vibe coding. Everyone on the team has to be able to explain what they merge.

- Before writing code for a feature, give a short plan (`/plan`) and wait for a yes.
- After a change, explain in plain language what each changed file does and why.
- Prefer small, readable steps over large generated dumps. If something is unclear, ask instead of guessing.
- To learn existing code, ask the `code-explorer` agent to trace how a feature works.

## Stack and commands

| Part | Where | Test / build |
|---|---|---|
| Backend: Spring Boot 4, Java 21, PostgreSQL, Flyway, JPA | `backend/` | `./mvnw test` |
| Android: Kotlin, Jetpack Compose, M3 | `android-client/` | `./gradlew test`, `./gradlew assembleDebug` |
| Chrome extension: WXT, React, TypeScript | `chrome-extension/` | `npm run compile`, `npm run build` |
| Local database | `compose.yaml` | `docker compose up -d` |

Backend packages: `backend/src/main/java/system/backend/<feature>/{api,application,domain,persistence/entity,persistence/repository}`. Controllers don't touch persistence, services don't embed SQL, API responses are DTOs, never JPA entities. Flyway owns the schema.

## Android UI testing (Maestro)

One-time setup: Java 17+ (Android Studio's bundled JBR works) and `curl -fsSL "https://get.maestro.mobile.dev" | bash`. Start an emulator from Android Studio and install the app (`./gradlew installDebug` in `android-client/`).

- **Claude drives the app:** `.mcp.json` registers Maestro's MCP server, so Claude Code can look at the screen, tap and check the UI on the running emulator. Approve the `maestro` server the first time Claude Code asks.
- **Repeatable flows:** UI tests live in `android-client/.maestro/*.yaml`. Run them with `maestro test android-client/.maestro/`. Add a flow for each feature's main path, and keep flows readable: they double as a description of what the screen does. Google sign-in can't be automated, so launch with the argument `testAccount: true` to open an empty signed-in app (debug builds only), as `navigation.yaml` does.
- **Debugging a flow:** `maestro studio` opens a browser UI to inspect elements and record steps.

## Claude Code setup

`.claude/` holds a trimmed set of agents, commands, skills and rules from Everything Claude Code. See [.claude/README.md](.claude/README.md).
