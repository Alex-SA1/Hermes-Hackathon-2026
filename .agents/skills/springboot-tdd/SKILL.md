---
name: springboot-tdd
description: Use when a Spring Boot change has meaningful behavior to test, especially authorization, repository queries, migrations, or relay idempotency.
---

# Spring Boot tests

1. Identify the behavior and failure mode before selecting a test level.
2. Use a unit test for domain or service decisions, a JPA integration test for query behavior, and an API test for HTTP mapping or authorization. Prefer real PostgreSQL for migration and database specific behavior when the test setup supports it.
3. Assert outcomes and externally visible contracts, not method call counts or implementation structure.
4. Keep test data isolated and deterministic. Cover the important negative path alongside the happy path.
5. Run the focused test, then `./mvnw test`; explain any unrun checks.

Adapted from `.claude/skills/springboot-tdd/SKILL.md` (ECC, MIT license in `.claude/ECC-LICENSE`).
