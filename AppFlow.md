# JSF SSO Application Flows

## Portal registration and first sign-in

1. Visit `http://127.0.0.1:8081`. The portal displays its unauthenticated landing page and a Sign in button.
2. `/auth/login` creates state and a PKCE verifier in the portal session. It redirects to port 8080 with the registered callback, requested scopes, and the verifier's SHA-256 challenge.
3. The IdP validates the client and callback before storing a pending request. The user sees the central login page. The page identifies the IdP as the service receiving the password.
4. A new user follows Create account. The session retains the pending authorization request. A successful asynchronous registration returns the user to login, with a success message and no privileged role assigned.
5. The login form obtains a session CSRF token, validates required fields, and submits credentials only to the IdP. Successful login rotates the session identifier, preserves pending authorization, and obtains a fresh CSRF token.
6. The user sees consent containing the registered client name, each requested permission, and distinct Approve and Deny actions. Rendering uses text nodes, not HTML interpolation of client metadata.
7. Approve consumes the pending request and creates a one-use authorization code. The IdP sends a 303 redirect to the exact callback with code and unchanged state. A consent decision record captures the result.
8. The portal consumes the matching stored state, exchanges the code with its backend secret and PKCE verifier, and stores tokens in its own server session. The response redirects to a clean `/` URL.
9. The portal fetches its access token from its own backend into memory, then calls its protected resource with a bearer header. Its custom filter validates RS256 and revocation before the resource controller responds.

## Second application SSO

1. Visit `http://127.0.0.1:8082` and choose Sign in.
2. The dashboard creates its own state and verifier and redirects to the same IdP.
3. The browser sends the IdP cookie. A valid central session bypasses credential entry, but a new consent request is still shown.
4. Approval creates a separate code bound to the dashboard client and callback. The dashboard receives an audience-specific JWT through its backend exchange.
5. The dashboard's custom filter rejects a portal JWT. Each application displays its own signed-in view and independent logout action.

## Denial, expiry, and retry

| Event | Behavior | User recovery |
| --- | --- | --- |
| Consent denied | Callback receives `access_denied` and original state; no code or tokens | Return to unsigned-in landing page |
| Unknown client or unsafe callback | Local IdP error page, no external redirect | Contact application developer |
| Missing or mismatched callback state | Client rejects callback without exchanging code | Start a new login |
| Pending request expires | IdP shows expired request and safe retry instruction | Restart from the originating application |
| Authorization code expires or is reused | Token exchange returns `invalid_grant` | Start a new authorization |
| Central session expires during consent | Pending request remains bounded by its expiry; require login again | Sign in and approve a fresh valid request |
| IdP unavailable during resource validation | Resource access is denied; no stale authorization accepted | Retry when the service is reachable |
| Invalid login | Generic error, keep email, clear password | Correct credentials or retry after rate limit |

## Refresh and revocation

The frontend reacts to access-token expiry with one CSRF-protected refresh request to its own backend. That backend sends the refresh token and client credentials to the IdP. The IdP locks the old row, rotates the token, and issues a new access JWT without expanding scopes or extending the family lifetime. The backend replaces session tokens and returns only the access JWT to browser memory. A failed refresh returns the application to its unsigned-in view rather than retrying indefinitely.

Reusing a rotated refresh token revokes the family and its access tokens. The next protected call fails in every affected resource filter. An access-token-only revocation does not silently revoke other families. A client cannot revoke another client's token.

## Logout semantics

- Local logout: revoke that client's refresh family, invalidate its session, and clear frontend memory. The central IdP session remains active, so a later sign-in can use SSO.
- Central logout: POST with CSRF at the IdP, invalidate the central session, and explain that separately issued client grants are not automatically revoked by this action.
- Client disable or account disable: revoke affected grants and deny subsequent introspection and issuance. Existing client UI may remain visible until its next protected request fails.

Show these distinctions in the interface. Do not label local logout as global sign-out.

## Developer dashboard

The developer signs in at port 8080 and opens `/developer`. The dashboard obtains session-protected client data. Creating a client requires name, allowed scopes, and one or more exact callback URIs. On success, display client ID and a one-time secret with Copy controls. Closing the secret panel discards the plaintext secret. Later list responses never contain secrets or hashes.

Editing callback URIs requires validation and a version check. Secret rotation displays a confirmation explaining that the old secret stops working. Disabling a client requires confirmation and explains that its tokens will be revoked. The backend enforces ownership independently of which buttons the interface displays.

## Screen inventory and navigation

| Application | Screens | Navigation |
| --- | --- | --- |
| IdP | Login, registration, consent, developer dashboard, local error | Login links to registration; successful login resumes a pending request or opens developer dashboard |
| Portal | Signed-out landing, signed-in profile and protected panel, callback error | Sign in redirects to IdP; local logout returns to landing |
| Dashboard | Signed-out landing, signed-in overview and protected panel, callback error | Independent login and local logout; link to portal for SSO demonstration |

All asynchronous actions show loading, success, validation, expired-session, and network-failure states. Retried actions must not double-consume consent or race refresh tokens. Disable the initiating control while a mutation is pending and restore it on a recoverable failure.

## Shared persistence boundary

These journeys remain unchanged with Supabase PostgreSQL. Only `idp-server` connects to private schema `jsf_sso`; browser pages and demo clients never receive database credentials. User authentication remains implemented by the IdP, not Supabase Auth. A cloud database outage fails authentication and issuance safely and does not fall back to a local credential store.
