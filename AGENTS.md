# ClemenTime

Read [CLAUDE.md](CLAUDE.md) for the team's workflow and [master-prompt.md](master-prompt.md) for shared product decisions, privacy boundaries and the research behind detection thresholds. Follow both when planning and reviewing changes.

- Before coding a feature, share a short plan and wait for a yes. Work in small, readable steps. Ask when a requirement is unclear.
- Use one feature branch per feature (`feat/<name>`). Open a PR into `main` and use squash merge when the team approves merging. All changes to main go through PRs.
- After each change, explain in plain words what each changed file does and why it changed. When explaining existing code, trace a feature from its entry point to its data.
- Build features end to end on Android. Change the backend for auth, devices or encrypted relay work as needed. Port to Chrome last. Keep features cohesive and loosely coupled through application APIs or events. Keep each feature's repositories and entities private.
- Use the orange Material Design 3 theme on Android and follow [DESIGN-GUIDELINES.md](DESIGN-GUIDELINES.md). Use the research in the shared context for detection thresholds.
- Keep scope small. Reuse existing patterns, use descriptive names and immutable data, keep functions focused and handle errors explicitly. Validate external input at boundaries. Keep credentials outside source control and private data out of logs. Check authorization and use parameterized queries.
- For changes in a module, read its guide even when starting Codex from the root. See [backend](backend/AGENTS.md), [Android](android-client/AGENTS.md) and [Chrome extension](chrome-extension/AGENTS.md).
- Repository skills live in `.agents/skills/`. Their source material and the coding rules are adapted from Everything Claude Code under the [MIT license](.claude/ECC-LICENSE).
