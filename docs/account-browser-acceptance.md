# Account preview: real-browser acceptance protocol

AI-assisted engineering notes. This is a test plan, not evidence of a passing browser run. The preview is opt-in and must not be linked from the public anonymous demo until reviewed.

## Environment

Use a local Spring instance with the account-http profile and a provisioned synthetic account. Use a fresh browser context, no production credentials, and two distinct synthetic accounts with disjoint watchlists. Open /account-preview.html on the same origin as the backend. Never record passwords, cookies or CSRF token values in screenshots or traces.

## Acceptance matrix

| Scenario | Procedure | Required observation |
| --- | --- | --- |
| Initial anonymous session | Open preview and click Check session | No membership rendered; sign-out disabled after reconciliation |
| Successful login | Sign in with synthetic account A | Password cleared immediately; membership visible only after both me and watchlist succeed |
| Partial read failure | Intercept GET /account/watchlist with HTTP 503 after successful /account/me | Session unconfirmed; no membership; sign-out disabled |
| Expired session | Return HTTP 401 from /account/me during refresh | Anonymous state; membership cleared |
| Failed logout | Abort POST /account/logout, then allow reconciliation | UI reflects server session, not assumed logout success |
| Pending login navigation | Delay POST /account/login, navigate to a same-origin neutral page, return with browser Back | No stale membership or enabled controls before fresh reconciliation |
| Cross-tab logout | Sign in A, navigate away, sign out in another tab sharing the context, return | No A membership after restoration; server session rechecked |
| Account switch | While preview is away, sign out A and sign in B in another tab, then return | Only B membership after reconciliation |

## Distinguish browser restoration from reload

Register a pageshow listener before navigating and record only event.persisted (boolean), not account data. A real BFCache case requires persisted=true. A reload with persisted=false is useful separate coverage but cannot satisfy the BFCache acceptance criterion. Run in Chromium and Firefox where available; report unsupported or ineligible caching as skipped, not passed. Browser automation interception and developer tools may affect BFCache eligibility, so repeat the restoration case without interception if necessary.

For pending-request tests, use an explicit request barrier rather than arbitrary sleeps. Release the barrier after navigation, and observe fresh GET /account/me and GET /account/watchlist requests after restoration. If navigation cancels the original request, record that separately from a completed delayed request. Assert the final DOM and intermediate hidden/disabled states, not just HTTP status.

## Security boundary and interview notes

The API adapter uses same-origin credentials, no-store fetches, CSRF headers and a generation counter to reject stale responses. The session controller reconciles actual server identity and membership even after failed authentication operations. The preview adds a page lifecycle gate so an old snapshot is not presented as current. These client measures are defense in depth, not authorization: server-side ownership checks and session invalidation remain mandatory. The preview does not currently edit watchlists.

## Evidence and release gate

Record browser/version, exact commit SHA, profile, scenario, persisted flag, result and redacted failure reason. Existing simulated DOM tests do not establish real BFCache behavior. Require exact-head Java and browser CI, dedicated browser evidence and review before merging or linking the preview publicly. No production deployment is required for this local acceptance protocol.
