# Chrome extension rules

- Use WXT, React, and TypeScript. Keep browser permissions narrow and WXT background, content, and popup responsibilities clear.
- Treat browser events as untrusted input. Validate data at boundaries and encrypt event payloads before sending them to the relay; never log tokens, keys, or readable wellbeing data.
- Use precise types and `unknown` with narrowing for external data. Avoid unhandled promises, stale React effects, mutable shared state, and direct state mutation.
- Keep rendering pure; put subscriptions and browser API work in effects or handlers with cleanup. Use semantic controls and keyboard accessible interactions.
- Follow the existing extension architecture and package scripts. Run `npm run compile` and `npm run build` when code changes.

Relevant Codex skill: `react-patterns`.
