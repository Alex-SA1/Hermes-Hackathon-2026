---
name: android-clean-architecture
description: Structure Android features, Room repositories and Compose state using the existing feature boundaries.
---

# android clean architecture

1. Trace a user action from the composable through the ViewModel to the repository and Room DAO. Give each layer only the dependencies needed for that action.
2. Expose an immutable screen state and explicit actions. Put shared business decisions in domain code and map storage types at the repository boundary. Wire dependencies in the existing AppContainer.
3. Verify the domain behavior with a fake repository and the main UI path with a Maestro flow.
