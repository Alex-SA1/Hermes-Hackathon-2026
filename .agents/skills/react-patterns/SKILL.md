---
name: react-patterns
description: Use for WXT extension components, custom hooks, browser subscriptions, forms and accessibility.
---

# react patterns

1. Start with a typed component contract. Keep transient state local, lift shared state to its nearest owner and compute derived values during render.
2. Wrap reusable browser subscriptions in custom hooks and return cleanup functions. Keep hook dependencies accurate and handle loading, failure and stale responses explicitly.
3. Use semantic controls, visible labels, keyboard interaction and stable keys. Measure before adding memoization. Run the extension compile and build scripts.
