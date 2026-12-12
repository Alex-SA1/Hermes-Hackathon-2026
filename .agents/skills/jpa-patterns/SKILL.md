---
name: jpa-patterns
description: Use for JPA entities, Spring Data queries, Flyway migrations or transaction performance.
---

# jpa patterns

1. Design the Flyway migration and JPA mapping together. Make nullability, ownership, constraints and deletion behavior explicit.
2. Use parameterized repository queries. Keep transactions in application services and use DTO projections or intentional fetch plans for lists to avoid N+1 queries.
3. For pagination, use stable sorting and indexes that match the filters. Verify the migration and query behavior on PostgreSQL, including duplicate writes or concurrent updates when relevant.
