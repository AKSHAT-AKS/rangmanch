# Account session security contract

Status: proposed HTTP integration; the existing AccountAuthentication service only returns an Optional<Long> account identity. The current Maven build includes spring-security-crypto, not the servlet security starter. No HTTP login or session protection is implemented by this document.

## Integration design

- Add the Boot-managed security starter and security test dependency together with explicit filter chains. Inventory existing public demo routes and preserve their behavior; do not rely on Boot's generated user or blanket permitAll for account routes.
- Put new account endpoints under /api/account. Use a dedicated chain matching that namespace, with default deny for unrecognized routes. Keep existing demo data separate from account-owned data.
- Adapt AccountAuthentication to a Spring AuthenticationProvider; return an authenticated principal containing only the database account ID, never the Account entity or password hash. Map empty results to generic bad credentials. Erase raw credentials after verification.
- Use framework-managed authentication and session persistence, rotate the session ID on login, invalidate the session on logout. If a custom controller is used instead, explicitly invoke the session authentication strategy and save the SecurityContext through its repository.
- Require CSRF tokens for login, logout and all account mutations. A same-origin client may obtain a token from a dedicated GET endpoint; never put it in a URL. Refresh it after login/logout. Do not disable CSRF globally.
- Use HttpOnly session cookies, SameSite=Lax, Secure in HTTPS deployments, and a bounded inactivity timeout. Do not store credentials or session IDs in localStorage.
- Enforce ownership using the authenticated account ID in repository queries, not a caller-supplied owner ID. Do not migrate anonymous demo collections into an account implicitly.
- Before public exposure, implement bounded login throttling and request-size limits; BCrypt cost 12 makes unlimited requests expensive. Avoid logging credentials, tokens or session IDs.

## Release gates (not yet executed)

| Scenario | Required result |
| --- | --- |
| Anonymous GET of existing demo root and catalog | Existing response unchanged |
| Anonymous GET of private account data | 401, no data |
| Login POST without CSRF token | 403 |
| Unknown login and wrong password with valid CSRF | Same generic failure response |
| Valid login with pre-existing session | Session ID changes; subsequent request resolves account ID |
| Account A requests account B's collection | No disclosure or mutation |
| Logout POST without CSRF | 403 |
| Logout POST with CSRF | Session invalidated; subsequent private request returns 401 |
| Unrecognized account route | Denied |
| Repeated failed login | Bounded resource use and throttling |

Use synthetic accounts in MockMvc integration tests and verify cookie attributes and session rotation in an actual servlet container before deployment. Run Java and browser workflows at the exact PR head. A passing static browser demo does not establish Java authentication security.

## Interview notes

Authentication establishes identity; authorization decides whether that identity may access a resource. CSRF protection is needed because browsers automatically attach session cookies. Session fixation protection changes the identifier when privilege changes. Password hashing alone provides none of these guarantees.

References: [Spring Security 6.5 session management](https://docs.spring.io/spring-security/reference/6.5/servlet/authentication/session-management.html), [CSRF](https://docs.spring.io/spring-security/reference/6.5/servlet/exploits/csrf.html).
