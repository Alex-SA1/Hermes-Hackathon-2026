---
name: kotlin-testing
description: Use for focused Android Kotlin tests of ViewModels, coroutines, Room repositories, and domain behavior.
---

# Kotlin testing

1. Select the smallest test that checks an observable requirement. Use the project's existing JUnit and test libraries; do not add Kotest, MockK, Kover, or KMP tooling solely because the original Claude skill mentions them.
2. Use fakes for repository contracts when testing use cases or ViewModels. Use coroutine test dispatchers and virtual time for asynchronous behavior.
3. Test Room queries and migrations with an integration test when persistence behavior is the risk. Avoid tests that repeat implementation details.
4. Cover errors and cancellation when they affect UI state or synchronization.
5. Run the focused test and `./gradlew test`; use `./gradlew assembleDebug` for code that affects packaging or resources.

Adapted from `.claude/skills/kotlin-testing/SKILL.md` (ECC, MIT license in `.claude/ECC-LICENSE`).
