---
name: kotlin-coroutines-flows
description: Use for Android coroutine, Flow, StateFlow, background sync, and lifecycle work.
---

# Coroutines and Flow

1. Use structured scopes such as `viewModelScope`, `coroutineScope`, and WorkManager's worker scope. Do not use `GlobalScope`.
2. Preserve cancellation; rethrow `CancellationException` when a broad catch is necessary. Use `finally` for cleanup.
3. Expose immutable `StateFlow` or `Flow` from ViewModels and repositories. Update collections with copies, and collect with lifecycle awareness.
4. Use appropriate dispatchers for blocking or CPU work, but do not wrap Room's suspend APIs in unnecessary dispatcher switches.
5. Use `combine`, `stateIn`, and `SharingStarted` where they simplify actual state sharing. Keep one off effects separate from persistent UI state.
6. Test concurrency, cancellation, retry, and Flow emissions with the project's available coroutine test tools when behavior warrants it.

Adapted from `.claude/skills/kotlin-coroutines-flows/SKILL.md` (ECC, MIT license in `.claude/ECC-LICENSE`).
