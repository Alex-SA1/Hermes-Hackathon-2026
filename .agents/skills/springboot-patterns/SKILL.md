---
name: springboot-patterns
description: Use for ClemenTime Spring Boot API or application service work, including endpoint design, validation, transactions, error handling, and observability.
---

# Spring Boot patterns

1. Read `backend/AGENTS.md` and the neighboring feature packages before designing an endpoint.
2. Keep the controller responsible for HTTP and validated request/response DTOs. Put use cases and transaction boundaries in application services and data access in Spring Data JPA repositories.
3. Use constructor injection. Use records for simple immutable DTOs. Map entities to domain or response types at the boundary.
4. Choose stable route names, explicit status codes, pagination for growing lists, and consistent problem responses. Make retries safe with idempotent operations where needed.
5. Add correlation IDs and useful failure logs without emitting tokens, decrypted data, or sensitive user content.
6. Verify with a focused test and `./mvnw test` when backend code changes. Avoid caching or asynchronous work until a use case needs it.

Adapted from `.claude/skills/springboot-patterns/SKILL.md` (ECC, MIT license in `.claude/ECC-LICENSE`).
