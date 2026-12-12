---
name: kotlin-testing
description: Use when adding Kotlin tests for Android domain logic, ViewModels, Room or Compose.
---

# kotlin testing

1. Start with one observable behavior and make the test fail for the intended reason. Use the existing JUnit setup and supply fake repositories or clocks for deterministic results.
2. Exercise success, empty and failure states. For asynchronous code, control completion or virtual time with the test facilities available in the module. Avoid wall-clock sleeps.
3. Keep pure Kotlin cases in src/test and device-dependent Room or Compose cases in src/androidTest. Run the relevant Gradle test task and rerun after simplifying the implementation.
