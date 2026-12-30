# Account UI integration state machine (AI-assisted design)

This is a proposed integration, not an implemented UI. Keep the public static demo independent of the opt-in Spring account-http profile. The account adapter is at src/main/resources/static/account-api.js.

## State and transitions

| State | Event | Next state / action |
| --- | --- | --- |
| Anonymous | explicit login | Authenticating; disable account controls |
| Authenticating | login resolves | Reconciling; read identity and membership |
| Authenticating | login rejects | Reconciling; login may have succeeded before CSRF refresh failed |
| Reconciling | identity and membership succeed | Ready; replace snapshot atomically |
| Reconciling | identity returns 401 | Anonymous; erase account snapshot |
| Reconciling | other failure | Uncertain; disable writes, offer explicit refresh |
| Ready | save/remove | mark title pending; do not claim success until response |
| Ready | logout | Signing out; hide account snapshot immediately |
| Signing out | logout settles | Reconciling; verify identity even on failure |

Do not infer anonymous status from a network error. In particular the adapter's login includes a second CSRF fetch after the login POST; rejection at that point does not prove credentials were rejected. Logout failure also does not prove the session ended.

## Snapshot consistency

The adapter's generation protects against cross-session responses, but does not order reads relative to successful writes within the same session. A GET dispatched before a PUT may return after it and overwrite the new membership if the UI blindly applies the GET.

Maintain a UI epoch (increment before authentication or reconciliation) and a membership revision (increment on every mutation start and settlement). Capture both when starting a snapshot read; apply only if both still match and no writes are pending. Otherwise discard and schedule one fresh reconciliation when the pending count reaches zero. Never loop automatically on network failure. Use a single in-flight reconciliation per epoch and coalesce refresh requests. Keep the anonymous watchlist separate; do not migrate it implicitly.

Render identity and membership only after both reads complete for the same epoch. Treat IDs as numeric catalogue identifiers, not HTML. Use textContent for any displayed server-derived values. Never store credentials or CSRF tokens in browser storage. Clear password input after submission.

## Deterministic integration acceptance cases

Use controlled promises in unit tests and synthetic provisioned accounts in browser tests.

1. Start a membership GET returning []; save title 7 successfully; resolve the older GET. It must not erase title 7. Reconciliation must eventually show the server snapshot.
2. Start identity/membership reads; switch accounts before they resolve. Neither old response may render.
3. Login POST succeeds but fresh CSRF GET fails. The UI must not claim invalid credentials; explicit reconciliation determines identity.
4. Logout POST fails with a network error. Hide the old snapshot and require reconciliation; do not assert the server session ended.
5. A save response is lost after server commit. Display uncertainty until a fresh GET confirms membership; do not automatically repeat the mutation.
6. Run the static demo without Spring. Existing anonymous interactions must work without requests to /account endpoints.

## Review boundary

This design adds no endpoints or deployment changes. Before exposing an account UI, verify the actual Spring static-resource entry point and catalogue ID mapping; the adapter alone is not a public deployment. Require exact-head CI, browser tests for the cases above, and the existing account security gates. Do not advertise persistent accounts on the portfolio until a verified runtime supports them.

Interview note: session epochs and mutation revisions solve different problems: cross-session isolation versus stale snapshots within a session. Neither guarantees server-side transaction completion after a network failure.
