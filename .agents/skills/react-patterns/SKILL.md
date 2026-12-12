---
name: react-patterns
description: Use when building or reviewing WXT extension popup UI, React components, hooks, and TypeScript browser integrations.
---

# React in WXT

1. Read `chrome-extension/AGENTS.md` and identify whether work belongs in WXT background, content, or popup code.
2. Keep render pure and derive values from props and state. Put browser API calls, subscriptions, timers, and network work in effects or handlers with cleanup.
3. Call hooks at the top level and keep dependency lists complete. Use `const` and precise TypeScript types; narrow untrusted messages from `unknown`.
4. Keep state near its consumers. Add context or an external store only for a demonstrated shared need. Use stable keys for dynamic lists.
5. Use semantic HTML, labels, keyboard access, and clear loading/error states.
6. Validate and encrypt event data before relay upload. Run `npm run compile` and `npm run build` after extension changes.

Adapted from `.claude/skills/react-patterns/SKILL.md` (ECC, MIT license in `.claude/ECC-LICENSE`).
