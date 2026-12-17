# Persistent collections: implementation contract

Status: proposed, not implemented. The current Java prototype uses session watchlists and anonymous display-name reviews; its H2 file database does not make session state durable. The public static demo is a separate synthetic experience, not an authenticated Java deployment.

## Data and ownership

Introduce an account with an immutable generated ID and unique normalized login. Store only adaptive password hashes using Spring Security's PasswordEncoder. A collection has an owner account foreign key and a name; a collection item references a collection and an existing catalogue title. Enforce uniqueness on (collection_id, title_id) in the database, not only in Java. Deleting a collection deletes its membership rows, never catalogue titles or journal reviews.

Derive the owner from the authenticated principal, never from a submitted owner ID or display name. Scope every collection lookup by both collection ID and owner ID, including reads, exports, rename, delete and membership changes. Return 404 for missing or foreign collections to avoid disclosing existence. Keep writes transactional; concurrent duplicate adds must leave one membership row and return a controlled response rather than a generic 500.

## Delivery sequence

1. Add Spring Security and account persistence with synthetic test accounts. Require authentication for collection routes; retain CSRF protection on browser writes. Do not expose anonymous review writes publicly.
2. Add collection and membership entities, constraints and owner-scoped repository methods. Introduce versioned migrations before production; current Hibernate ddl-auto=update is development-only.
3. Add transactional service and controller operations. Do not migrate anonymous session data automatically into an account; require explicit user confirmation if migration is later supported.
4. Connect templates only after integration tests pass. Keep static demo data isolated. Do not deploy the Java backend to a public URL until access controls and moderation are verified.

## Acceptance tests

| Scenario | Expected result |
| --- | --- |
| Anonymous request to private collection | Authentication required |
| Authenticated A reads or mutates B's collection by ID | 404, B's data unchanged |
| A submits B's owner ID | Ignored or rejected; never creates B-owned data |
| Browser mutation without CSRF token | 403, no database change |
| A adds same title twice or concurrently | Exactly one membership row |
| A deletes collection | Membership removed; title and review retained |
| A signs out and signs back in | Collection remains available to A |
| Application restarts with same persistent test database | Collection remains available |
| B exports A's collection | 404, no exported content |

Use isolated synthetic accounts and titles. Run HTTP integration tests with two independent authenticated sessions and assert database state after rejected mutations. Use a temporary file database for restart tests; in-memory tests alone cannot prove restart durability. PostgreSQL compatibility requires separate verification before claiming support.

## Interview notes

Authentication establishes identity; authorization checks access to a specific resource. A valid session alone cannot prevent insecure direct object references. A composite uniqueness constraint protects invariants under concurrency even when two requests pass an application-level existence check. Transactions define the atomic boundary for membership mutations. CSRF protection is separate from ownership checks because browsers automatically attach session cookies.

No paid hosting, external metadata, or real user records are required for this milestone.
