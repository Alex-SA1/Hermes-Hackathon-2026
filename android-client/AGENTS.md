# Android rules

- Android is the control plane and source of truth for readable wellbeing data. Store it in Room; keep the server limited to authentication, device metadata, and encrypted relay.
- Keep feature UI, state, use cases, and data access together while preserving layer boundaries. ViewModels manage UI state; repositories own Room and network access; domain logic must not depend on Android framework classes.
- Use idiomatic Kotlin: `val` by default, null safe APIs, sealed state where helpful, and explicit error states. Preserve coroutine cancellation and use lifecycle aware scopes and Flow collection.
- Follow Material Design 3 with the orange palette and accessible labels. Keep composables free of database and network side effects.
- Store credentials and keys using the existing secure storage and Android Keystore patterns. Never log tokens, keys, journal content, or decrypted relay payloads. Treat cleartext networking as debug only.
- Add focused tests for meaningful behavior. UI flows belong in `.maestro/*.yaml`; run `./gradlew test` and `./gradlew assembleDebug` when Android code changes.

Relevant Codex skills: `android-clean-architecture`, `kotlin-coroutines-flows`, `kotlin-testing`.
