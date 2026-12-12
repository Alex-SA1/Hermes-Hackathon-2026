---
name: android-clean-architecture
description: Use when adding Android features with Compose, ViewModels, Room, repositories, use cases, and local first data flow.
---

# Android feature architecture

1. Read `android-client/AGENTS.md` and trace the neighboring feature. Keep related UI, state, use cases, and data code together.
2. Model the data and user action first. Room holds readable wellbeing data. Repositories coordinate Room, secure storage, and network operations; use cases hold decisions; ViewModels expose UI state.
3. Keep domain types free of Android and persistence concerns. Map Room entities and network DTOs at data boundaries.
4. Make loading, empty, success, and failure states visible. Compose functions should render state and emit actions, with no network or database work in the render body.
5. Use Material 3, the orange design system, accessible semantics, and existing navigation patterns.
6. Test meaningful logic and run Android unit/build checks. Add a Maestro flow for a feature's main UI path when it can be automated.

Adapted from `.claude/skills/android-clean-architecture/SKILL.md` (ECC, MIT license in `.claude/ECC-LICENSE`).
