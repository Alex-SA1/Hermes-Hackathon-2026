---
name: jpa-patterns
description: Use for ClemenTime PostgreSQL, Flyway, Spring Data JPA entities, repositories, relationships, and query performance.
---

# JPA and Flyway

1. Inspect the current schema, migration history, and repository conventions before changing a table.
2. Design ownership, unique constraints, foreign keys, deletion behavior, and indexes from actual query patterns. Keep internal users separate from external login identities.
3. Add a versioned Flyway migration. Keep schema evolution compatible with existing rows and avoid editing applied migrations.
4. Keep JPA entities in the feature persistence package and avoid exposing them through API DTOs. Prefer lazy relationships and explicit query methods or projections for read paths.
5. Put queries in Spring Data repositories; use parameter binding. Watch for N+1 loading and unbounded result sets.
6. Test nontrivial mappings and queries against PostgreSQL when practical. Confirm Flyway validation and app startup.

Adapted from `.claude/skills/jpa-patterns/SKILL.md` (ECC, MIT license in `.claude/ECC-LICENSE`).
