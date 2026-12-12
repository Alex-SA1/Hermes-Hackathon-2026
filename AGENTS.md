# ClemenTime repository instructions

Read [CLAUDE.md](CLAUDE.md) and [master-prompt.md](master-prompt.md) before feature work. The master prompt is shared product context; explicit user decisions in the current conversation take precedence when it is stale. In particular, keep the current opaque session token design unless asked to change it, and use badges without XP.

## Working agreement

- Give a short plan before writing feature code and wait for approval. Explain each changed file and the reason for it in plain words when reporting the work.
- Use `feat/<name>` for each feature unless the user specifies a branch name. Open a PR into `main` and leave the squash merge to the team.
- Build features end to end on Android first. Change the backend for authentication, device management, and encrypted relay needs; port relevant behavior to the WXT extension afterward.
- Keep features cohesive and loosely coupled. Use another feature's application API or an event, never its repository or persistence entity.
- Follow the local first privacy model: Android Room is the source of truth for readable user data; the server stores authentication, device metadata, and opaque encrypted relay envelopes only.
- Use Material Design 3 and the orange palette in `DESIGN-GUIDELINES.md`. Build only what the task needs. Do not invent detection thresholds; use the research cited in `master-prompt.md`.
- Validate at boundaries, handle failures explicitly, and do not commit secrets or log tokens, credentials, private journal content, or decrypted payloads.
- Read surrounding code and the relevant architecture docs before changing a feature. Ask when a product decision is genuinely unresolved.

## Stack and checks

| Area | Directory | Checks |
| --- | --- | --- |
| Spring Boot 4, Java 21, PostgreSQL, Flyway, JPA | `backend/` | `./mvnw test` |
| Kotlin, Compose, Material 3, Room | `android-client/` | `./gradlew test`, `./gradlew assembleDebug` |
| WXT, React, TypeScript | `chrome-extension/` | `npm run compile`, `npm run build` |

When working from the root, read the guide for each module you touch: [backend](backend/AGENTS.md), [Android](android-client/AGENTS.md), or [Chrome extension](chrome-extension/AGENTS.md). Repo skills live in `.agents/skills/` and are adapted from the [licensed Claude materials](.claude/README.md).

For Android UI work, follow the Maestro workflow in [CLAUDE.md](CLAUDE.md). With Java and Maestro on PATH, register the server in your personal Codex configuration with `codex mcp add maestro -- maestro mcp`. Run `codex mcp list` to verify registration.
