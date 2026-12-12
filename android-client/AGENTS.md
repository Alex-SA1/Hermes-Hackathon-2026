# Android client

Build Kotlin features around local Room data, ViewModels and Jetpack Compose. Use the existing AppContainer for constructor injection. Keep composables focused on rendering immutable state and sending user actions to the ViewModel. Use val, data classes, sealed states, explicit null handling and lifecycle-bound coroutines. Propagate cancellation.

Follow the orange Material Design 3 theme. Keep keys in Android Keystore, use secure transport, validate external intents and avoid logging journal entries, tokens or relay plaintext.

Use JUnit for local logic, fakes for repository contracts and Android instrumentation for Room and UI behavior. Run `./gradlew test` and `./gradlew assembleDebug` here (use `gradlew.bat` on Windows). Add a readable Maestro flow in `.maestro/` for each feature's main path. Install the debug app on an emulator and run `maestro test .maestro/` here. Follow the existing navigation flow for the debug-only test account.
