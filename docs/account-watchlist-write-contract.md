# Account watchlist write contract (AI-assisted design note)

Baseline: PR #6 at 70d614f. The existing AccountWatchlistService derives a positive Long owner from an authenticated ROLE_ACCOUNT principal. AccountWatchlistRepository lists and deletes by owner; AccountWatchlistEntry has a unique (account_id, title_id) constraint and an account foreign key. HTTP writes are currently denied. This note specifies the next implementation, not a shipped feature.

## Transaction design

Use a short service transaction at READ_COMMITTED. Validate the positive title ID against the authoritative local catalogue (not an external provider or client assertion). Acquire a pessimistic write lock on the existing Account row using AccountRepository and the authenticated ID; reject a missing account. Then check membership for that owner/title and insert only if absent. Keep the unique constraint as a final invariant. All account watchlist mutation paths, including removal, must acquire the same account lock before touching entries. Never accept an owner ID from the request. Do not hold the lock during network calls. If catalogue rows can be deleted concurrently, introduce a database foreign key or coordinated catalogue deletion before promising referential integrity.

This serializes writes for one account, including the case where no watchlist row exists yet; locking a nonexistent entry cannot provide that guarantee. Different accounts can proceed independently. Do not catch a generic integrity exception and return success inside a rollback-only transaction. Lock timeout or database failure must not be reported as a successful save. Keep the current read-only HTTP policy until integration tests pass.

## Proposed HTTP contract

PUT /account/watchlist/{titleId}: 204 for new or existing membership; 404 for unknown catalogue title; 400 for invalid ID; 401 for anonymous access; 403 for insufficient authority or missing CSRF token. DELETE on the same path: 204 whether membership exists or not. Neither operation reveals another account's membership. Responses must not expose entities or credential fields.

## Acceptance tests before enabling writes

- Two independent committed transactions concurrently add the same known title for one account: both succeed and exactly one row remains. Use a barrier before service invocation, bounded futures, and independent connections; do not wrap the whole test in a shared rollback transaction.
- Concurrent additions for different accounts of the same title both persist; removing one leaves the other intact.
- Repeated removal and repeated addition are idempotent; a concurrent add/remove yields a state consistent with either serialized order.
- Unknown, null, zero and negative IDs create no rows. Missing or stale authenticated account creates no rows.
- Anonymous, wrong-role and missing-CSRF HTTP requests cannot mutate state. A supplied foreign owner parameter cannot change the authenticated owner.
- Run the concurrency test against the intended production database dialect as well as the existing test database; H2 alone does not establish PostgreSQL behavior.

References: [Spring Data JPA locking](https://docs.spring.io/spring-data/jpa/reference/jpa/locking.html), [transaction boundaries](https://docs.spring.io/spring-data/jpa/reference/jpa/transactions.html).
