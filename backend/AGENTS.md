# Backend rules

- Organize each feature under `system.backend.<feature>` with `api`, `application`, `domain`, `persistence.entity`, and `persistence.repository` packages as needed.
- Controllers own transport concerns and DTO validation; application services own use cases and transaction boundaries; Spring Data JPA repositories own database access. Controllers must not call repositories, and services must not embed SQL.
- Keep API DTOs separate from JPA entities. Do not expose entities in responses or make one feature depend on another feature's entity or repository.
- Use Flyway for every schema change. Keep migrations additive and review indexes, uniqueness, foreign keys, and ownership constraints. Do not rely on Hibernate schema generation in deployed environments.
- Use constructor injection, focused transactions, explicit error mapping, and parameterized queries. Keep sensitive data out of logs. Check authorization and device ownership on every relevant operation.
- Preserve the local first boundary: the backend must not persist readable PatternEvent, CheckIn, JournalEntry, or Settings content. Relay payloads remain opaque and encrypted.
- Use the existing opaque session tokens and Google sign in flow unless a user request changes them.
- Test behavior that has a real failure risk, especially authorization, migrations, idempotency, and repository queries. Run `./mvnw test` from this directory.

Relevant Codex skills: `springboot-patterns`, `springboot-security`, `springboot-tdd`, `jpa-patterns`.
