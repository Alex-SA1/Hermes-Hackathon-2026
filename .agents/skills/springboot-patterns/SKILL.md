---
name: springboot-patterns
description: Use when adding or reviewing Spring MVC endpoints and application services.
---

# springboot patterns

1. Trace the nearest feature from controller to service to repository. Match its request validation, DTO mapping and error responses.
2. Put transaction boundaries around complete application operations. Keep HTTP and persistence details at their respective boundaries and inject dependencies through constructors.
3. Bound collection queries, choose stable ordering and check retry behavior for writes. Log enough context to diagnose failures while keeping tokens and relay contents private.
