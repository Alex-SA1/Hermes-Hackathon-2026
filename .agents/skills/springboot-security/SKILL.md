---
name: springboot-security
description: Use for Spring Security changes involving authentication, authorization, relay access or request validation.
---

# springboot security

1. Identify the caller and resource on every protected route. Review token validation and check ownership in the service before reading or changing the resource.
2. Validate request DTOs and sizes, bind query parameters and scope CORS to intended callers. Match CSRF protection to the authentication mechanism. Source secrets from external configuration.
3. Test missing and invalid credentials and attempts by one account to access another account's devices or envelopes. Check that errors and logs contain no tokens or plaintext.
