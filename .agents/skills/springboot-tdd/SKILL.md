---
name: springboot-tdd
description: Use when adding or changing backend behavior with JUnit and Spring Boot tests.
---

# springboot tdd

1. Write a failing test that describes observable behavior. Pick a plain service test for business logic, MockMvc for HTTP validation and auth, or a PostgreSQL-backed test for database behavior.
2. Make the smallest implementation pass. Check boundary cases and rollback or duplicate-request behavior where relevant. Name tests for the scenario and expected outcome.
3. Refactor with the test green. Run the backend Maven wrapper test task from backend/.
