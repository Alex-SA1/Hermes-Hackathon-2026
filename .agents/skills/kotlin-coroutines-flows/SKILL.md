---
name: kotlin-coroutines-flows
description: Use when implementing or reviewing asynchronous Android work, Flow collection or cancellation.
---

# kotlin coroutines flows

1. Give each operation an owner. Launch screen work in viewModelScope and expose read-only Flow or StateFlow to the UI. Collect with the screen lifecycle.
2. Keep blocking I/O off the main thread. Use map for derived values, combine for independent inputs and flatMapLatest when a new selection replaces an old one.
3. Propagate CancellationException when handling failures. Check what happens when the screen closes, a collector restarts or two requests complete out of order.
