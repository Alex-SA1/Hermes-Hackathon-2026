---
name: springboot-security
description: Use when adding or reviewing backend authentication, authorization, input validation, relay access, CORS, or secrets handling.
---

# Spring Boot security

1. Trace the existing Google sign in and opaque session token flow before changing authentication. Validate expiry and revocation as the current implementation requires.
2. Authorize every user and device scoped request server side. Check resource ownership in the application or repository operation; never trust a client supplied user ID.
3. Validate request DTOs and bind all query parameters. Return safe errors without exposing internal details.
4. Restrict CORS to intended origins. Treat forwarded headers as untrusted unless the proxy is configured to overwrite them. Apply rate limits where abuse would be costly.
5. Keep credentials, session tokens, service account files, and relay plaintext out of source, responses, and logs. Preserve the encrypted relay boundary.
6. Add tests for denied access, stale tokens, cross user access, and malformed inputs where those paths change.

Adapted from `.claude/skills/springboot-security/SKILL.md` (ECC, MIT license in `.claude/ECC-LICENSE`).
