# Account watchlist client contract (AI-assisted)

This describes the opt-in `account-http` Spring profile on the account-storage development branch, not the public static demo. The existing browser-session watchlist is separate; do not silently merge or overwrite either store.

## Same-origin request sequence

1. GET `/account/csrf`; retain the session cookie and read `headerName` and `token` from JSON. Do not persist the token in local storage or log it.
2. POST `/account/login` with URL-encoded `username` and `password` and the returned CSRF header. Expect 204 for a valid provisioned account. Login rotates the session; fetch a fresh CSRF token after login.
3. GET `/account/me` to obtain the authenticated account ID. GET `/account/watchlist` returns a JSON array of numeric title IDs, not title objects. Both reads are non-cacheable. Never send an account ID to select an owner.
4. PUT `/account/watchlist/{titleId}` saves an existing catalogue title; DELETE on the same path removes membership. Send the current session-bound CSRF header. Both return 204 with no body on success. Repeated operations are safe. Positive IDs are required; insertion of an unknown catalogue title returns 404. Removal of an absent membership is a no-op.
5. POST `/account/logout` with the current CSRF header; on success clear account-specific client state. Do not reuse the previous token or session.

## Client failure handling

- 401: discard authenticated UI state and request login; do not retry writes anonymously.
- 403: do not assume the cause is an expired token; authorization can also fail. Refresh identity and CSRF state before allowing an explicit user retry.
- 400/404: show a validation/catalogue error without optimistic success.
- Network failure: reconcile with a fresh GET before showing a final membership state. A lost response does not prove a transaction failed.
- Serialize UI mutations per title or discard stale responses; do not let an older GET overwrite a newer confirmed mutation. Clear pending responses when switching accounts.

## Persistence and review gates

The controller delegates to the service, which derives ownership from the authenticated Long principal and ROLE_ACCOUNT. The service validates catalogue membership on insertion, locks the account row in a READ_COMMITTED transaction, checks membership, and inserts only when absent. Removal uses the same account lock. This is not a guarantee of catalogue referential integrity under concurrent catalogue deletion.

`AccountHttpBoundaryTest` exercises real login, session rotation, logout, CSRF, anonymous rejection and cross-account isolation with synthetic records and H2. `ConcurrentWatchlistServiceTest` exercises service-level competing mutations. Run the repository Java and browser CI on the exact review head before merge. Before public activation, verify PostgreSQL locking and migrations, secure session cookie settings under HTTPS, login abuse controls, account provisioning, and the separation from anonymous review routes. No public registration or production readiness is implied by this contract.

## Frontend acceptance checklist

- Two independent authenticated sessions see only their own memberships.
- Reload restores server membership; failed writes do not appear as confirmed saves.
- Login and logout refresh or clear identity and token state respectively.
- Missing CSRF and anonymous writes fail; spoofed owner parameters cannot select another account.
- Static demo and existing session-only flows remain usable without the opt-in backend.

Interview note: idempotent HTTP semantics help recover from uncertain network outcomes, but database uniqueness and transaction serialization are what preserve the membership invariant across concurrent requests.
