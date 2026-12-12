# Spring backend

Use Java 21 and Spring Boot 4. Organize packages by feature under `system.backend`, with API, application, domain and persistence packages. Controllers accept validated DTOs and call application services. Services own transactions and use constructor-injected repositories. Keep SQL in persistence and return DTOs at API boundaries.

Prefer records for immutable DTOs, descriptive exception types and Optional for possibly absent return values. Map failures consistently and give clients safe error messages. Check identity and resource ownership, bind query parameters and externalize secrets. Store only auth, device and encrypted relay data.

Cover service behavior with focused unit tests, HTTP contracts with Spring MVC tests, and persistence changes against PostgreSQL. Run `./mvnw test` here (`mvnw.cmd test` on Windows). Flyway owns schema changes.
