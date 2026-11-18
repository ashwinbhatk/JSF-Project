# JSF SSO Technical Specification

## Runtime and topology

| Module | Port | Responsibilities | Persistence |
| --- | --- | --- | --- |
| `idp-server` | 8080 | Credentials, central sessions, consent, OAuth endpoints, registry, RSA keys, profile API | Supabase database `postgres`, private schema `jsf_sso` through JPA/Hibernate |
| `client-portal` | 8081 | Confidential client flow, portal UI, JWT-protected resources | Server session only; no user credentials |
| `admin-dashboard` | 8082 | Independent confidential client flow, dashboard UI, JWT-protected resources | Server session only; no user credentials |

The parent POM aggregates exactly these modules. Each produces an independently runnable Spring Boot executable JAR. No fourth shared module is introduced. Use Java 21 and Spring Boot 3.5.16 dependency management for embedded Tomcat, Spring MVC, Spring Security, Hibernate, and Jakarta APIs. Use Spring Security OAuth2 JOSE support for RS256 encoding and decoding, without substituting a different authorization server framework. Persistence uses the shared Supabase PostgreSQL project `gudvqabmairihgogjhkv`. Frontends use HTML5, CSS3, vanilla JavaScript, and same-origin `fetch`.

`DispatcherServlet` is the MVC front controller within each application. Servlet and Spring Security filters run before it. Static assets are served through Spring MVC resource handling.

## Request security pipeline

1. Tomcat accepts the request and applies normal request size and timeout limits.
2. Spring Security loads the appropriate session or an empty stateless context.
3. CSRF protection checks unsafe requests on cookie-authenticated endpoints.
4. The custom `JwtAuthenticationFilter`, implemented with Jakarta Servlet APIs through `OncePerRequestFilter`, validates protected bearer routes before `AuthorizationFilter`.
5. Authorization checks scope, role, and ownership as applicable.
6. `DispatcherServlet` dispatches the controller; the controller calls a service; repositories persist domain state.

Register each custom filter only inside its security chain, not twice through servlet auto-registration. Use distinct ordered chains for stateless `/api/**` bearer resources and session-based IdP UI/registry routes. Protocol endpoints have their own explicit matchers and client authentication. Disable form-login redirects for JSON APIs. Never persist a bearer authentication context into the central login session.

Public routes are an explicit allowlist: assets, page shells, CSRF bootstrap, registration/login, authorization initiation, and JWKS. Page shells contain no secrets; their data endpoints enforce authentication. Unmatched application routes are denied unless deliberately mapped.

## Configuration and secrets

Use the untracked `.env` file or environment variables `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `IDP_ISSUER`, `KEY_ENCRYPTION_SECRET`, and per-client `OAUTH_CLIENT_ID`, `OAUTH_CLIENT_SECRET`, and `OAUTH_REDIRECT_URI` configuration. Client secrets exist only in backend configuration and hashed IdP records. `KEY_ENCRYPTION_SECRET` is a Base64-encoded 32-byte AES key, stored outside Git and the database. Missing required secrets fail startup.

Development issuer: `http://127.0.0.1:8080`. Use the same host spelling throughout redirects and browser sessions. Development HTTP redirects are allowed only for literal loopback hosts. Other registered callbacks require HTTPS. Exact callback URI matching includes scheme, host, port, path, and query. Reject fragments, user-info, wildcards, and unsupported schemes. No browser-provided URL is fetched by the server.

Use cookies `JSF_IDP_SESSION`, `JSF_PORTAL_SESSION`, and `JSF_ADMIN_SESSION`, with `HttpOnly`, `SameSite=Lax`, path `/`, and `Secure` outside loopback development. Cookies do not isolate by port, so unique names are mandatory. Session idle timeout is 30 minutes. Rotate the session identifier on login. Keep CSRF tokens bound to each session, obtained through a same-origin JSON bootstrap endpoint. Do not enable permissive CORS.

## Browser and authentication endpoints

| Endpoint | Access and request | Success | Failure |
| --- | --- | --- | --- |
| `GET /api/session/csrf` | Public session bootstrap | 200 token and header name; no-store | 503 on unavailable session service |
| `POST /auth/register` | CSRF, JSON `{email,displayName,password}` | 201 public profile; no automatic privileged role | 400 validation; 409 unavailable email |
| `POST /auth/login` | CSRF, JSON `{email,password}` | 200 profile and safe internal next-page path | 401 generic invalid credentials; 429 rate limit |
| `GET /auth/session` | Central session | 200 public profile and roles | 401 if absent or expired |
| `POST /auth/logout` | Central session and CSRF | 204; invalidate IdP session | 403 invalid CSRF |
| `GET /api/me` | Bearer JWT, `profile` scope | 200 subject and display name; email only with `email` scope | 401 invalid token; 403 insufficient scope |

`/api/session/csrf` is an explicit exception to the bearer `/api/**` chain. Validate email length <= 254, display name 1-100 characters, and password 12-72 UTF-8 bytes without truncation. Normalize email with trim and lowercase using a locale-independent operation. Rate-limit login and registration by source and normalized account with bounded retention. Never log submitted passwords or include password hashes in DTOs.

## OAuth endpoint contracts

All token and revocation requests use `application/x-www-form-urlencoded`. Confidential clients authenticate with HTTP Basic credentials; support body `client_id` and `client_secret` only when Basic is absent. Reject ambiguous multiple authentication methods. Never accept secrets in query parameters. Responses containing credentials use `Cache-Control: no-store` and `Pragma: no-cache`.

| Endpoint | Contract |
| --- | --- |
| `GET /oauth2/authorize` | Require `response_type=code`, registered active `client_id`, exact `redirect_uri`, bounded nonempty `state`, supported space-separated `scope`, `code_challenge`, and `code_challenge_method=S256`. Store validated pending request in the IdP session under an opaque request ID. Redirect to login if unauthenticated, otherwise consent. |
| `GET /oauth2/consent` | Require central session and pending request ID; return trusted application name, displayable scope descriptions, and request ID. Never take application metadata from the browser. |
| `POST /oauth2/consent` | Require central session, CSRF, request ID, and `decision=approve` or `deny`. Atomically consume the pending request. Approval redirects with code and original state; denial redirects with `error=access_denied` and original state. |
| `POST /oauth2/token` | Authenticate client. For `grant_type=authorization_code`, require code, exact bound `redirect_uri`, and matching PKCE `code_verifier`. For `grant_type=refresh_token`, require the current refresh token. Return `access_token`, `token_type=Bearer`, `expires_in=300`, `refresh_token`, and `scope`. |
| `POST /oauth2/revoke` | Authenticate client; accept `token` and optional `token_type_hint`. Owned access token revocation marks it revoked. Owned refresh token revocation invalidates its family and associated access tokens. Return 200 even for unknown or other-client tokens. |
| `POST /oauth2/introspect` | Authenticate registered confidential client; accept `token`. Return active only for valid, unrevoked access tokens whose audience matches that client. Inactive response is `{active:false}`. Active response includes `sub`, `aud`, `scope`, `exp`, and `jti`. |
| `GET /.well-known/jwks.json` | Public RSA verification keys only: `kty`, `kid`, `use=sig`, `alg=RS256`, `n`, `e`. Never private parameters. |

Validate the client and callback before any redirect. For untrusted callback or unknown client, render a local 400 response with no external redirect. Once the callback is trusted, use standard OAuth errors such as `invalid_request`, `unsupported_response_type`, `invalid_scope`, and `access_denied`, preserving state. Token endpoint failures use 400 `invalid_grant` or `unsupported_grant_type`, and 401 `invalid_client` with the appropriate authentication challenge. All other APIs use consistent JSON `{error,message,requestId}` without internal exception details.

PKCE uses a 43-128 character RFC 7636 verifier and Base64url SHA-256 challenge. Codes have 60-second lifetimes, are random 32-byte values, and are persisted only as SHA-256 digests. In a database transaction, lock the code row, validate all bindings and expiry, mark consumption, and issue tokens. A second exchange must fail even under concurrent requests. Consent pending state expires after five minutes and supports separate request IDs for concurrent tabs.

## Token model and key lifecycle

Access JWTs expire after five minutes. Required claims are `iss`, `sub`, `aud`, `iat`, `exp`, `jti`, and space-separated `scope`. The header has `alg=RS256`, `typ=JWT`, and a recognized `kid`. Use RSA keys of at least 2048 bits. Limit clock skew to 30 seconds. Validate issuer, audience, algorithm, signature, timestamps, required claims, account status, client status, and revocation. Do not trust token-supplied key URLs.

The IdP checks access-token metadata in PostgreSQL. Both demo filters verify signatures with the configured IdP JWKS and call authenticated introspection on each protected request to enforce revocation. Use a two-second network timeout and fail closed if the IdP is unavailable. Unknown signing key IDs trigger one JWKS refresh, then denial. Normal JWKS refresh is bounded and cached for five minutes.

Refresh tokens are opaque random 32-byte values with stored SHA-256 digests, a family ID, and a fixed seven-day family expiry. Rotation locks the row and issues a successor in the same transaction. Reuse of a rotated token revokes the entire family, including active access tokens. Commit this revocation before returning `invalid_grant`; exception rollback must not undo it. A rotated token never extends the original family expiry.

Persist RSA public keys and AES-256-GCM encrypted PKCS#8 private keys in PostgreSQL. Each encryption uses a fresh 12-byte IV and a 128-bit authentication tag; bind the key ID as additional authenticated data. Bootstrap one active key transactionally. Rotation retains old public keys for outstanding access-token lifetimes plus skew. Retired private material is not needed for verification. Never delete a public key still referenced by valid tokens. Back up the encryption secret separately from the database.

## Client registry and ownership

Session-authenticated, CSRF-protected endpoints under `/developer/clients` list, create, update, disable, and rotate secrets. `GET` lists only the owner's clients. `POST` accepts name, redirect URI list, and allowed scopes; returns generated ID and one-time plaintext secret with 201. `PUT /{id}` updates the owner's metadata with optimistic version checking. `POST /{id}/rotate-secret` replaces the hash and returns a one-time secret. `DELETE /{id}` disables the client and revokes its grants. Unknown or non-owned IDs return 404. An explicit `ADMIN` role permits system-wide management; normal registration grants `USER` only. Rotate secrets without exposing existing hashes.

Supported delegated scopes are `profile` and `email`; requesting `email` also requires `profile`. No delegated scope grants system administrator rights. Consent is explicit on each new authorization request in this delivery.

## Demo client backend contracts

- `GET /auth/login`: generate session-bound state and PKCE verifier, then redirect to the IdP.
- `GET /auth/callback`: compare and consume state, handle denial, exchange code server-side, store tokens in the server session, and redirect to `/` without code or token parameters.
- `GET /auth/token`: authenticated same-origin session route returns only the access token with no-store. Frontend keeps it in memory and supplies `Authorization: Bearer` to protected APIs. Refresh token and client secret never reach JavaScript.
- `POST /auth/refresh`: session plus CSRF, rotate refresh token server-side, then return the new access token. Serialize refresh per session.
- `POST /auth/logout`: session plus CSRF, revoke the refresh family, clear local session and browser memory. If IdP revocation fails, clear local state and show that central revocation could not be confirmed.
- `GET /api/profile` and `GET /api/protected`: custom JWT filter and `profile` scope; return data specific to the owning application.

## Persistence, deployment, and validation

`Schema.md` is authoritative for relational names and constraints. Use explicit migration SQL and Hibernate `ddl-auto=validate`; do not silently modify live schema. Store timestamps in UTC. Wrap code consumption, refresh rotation, and revocation in service-level transactions. Disable Open Session in View and use DTOs at controller boundaries.

Use JUnit and Spring Boot tests for services, MockMvc tests for filters and contracts, and PostgreSQL integration tests for transaction behavior. Do not replace PostgreSQL with an in-memory database in persistence verification. Final verification starts all three JARs and exercises the complete browser flow plus malicious and replay cases. Production requires HTTPS termination, managed secrets, backups, and monitoring; local loopback demonstration is the initial deployment target.

## Protocol references

- OAuth 2.0: https://www.rfc-editor.org/rfc/rfc6749
- PKCE: https://www.rfc-editor.org/rfc/rfc7636
- Token revocation: https://www.rfc-editor.org/rfc/rfc7009
- Introspection: https://www.rfc-editor.org/rfc/rfc7662
- OAuth security: https://www.rfc-editor.org/rfc/rfc9700
- Servlet security pipeline: https://docs.spring.io/spring-security/reference/servlet/architecture.html

## Supabase connection and migration

Use project `gudvqabmairihgogjhkv`, database `postgres`, and Session Pooler host copied from the project's Connect panel. Set `DB_USERNAME=postgres.gudvqabmairihgogjhkv` and `DB_URL=jdbc:postgresql://<POOLER_HOST>:5432/postgres?sslmode=require`; keep `DB_PASSWORD` local. This changes persistence only. Supabase Auth, browser SDKs, and API keys are not used for application authentication.

The IdP imports `optional:file:.env[.properties],optional:file:../.env[.properties]`. Process environment variables override file values. Files use Java properties syntax, not shell syntax. The later parent import takes precedence when both files exist, so maintain only one root `.env` for the checkout.

HikariCP uses maximum pool size 5, minimum idle 1, connection timeout 30000 ms, maximum lifetime 600000 ms, and keepalive 60000 ms. Each developer process consumes a separate pool; stop unused IdP instances to conserve shared capacity. Hibernate and Hikari both select private schema `jsf_sso`. Keep `ddl-auto=validate` and automatic SQL initialization disabled.

Run either schema wrapper in `scripts/`. Both invoke the same small JDBC utility through Maven without a database CLI. It applies V001 transactionally with an advisory lock, and never drops existing data. Existing incompatible definitions must be resolved by a reviewed follow-up migration.

`mvn test` includes `PersistencePostgresIT` and requires configured cloud credentials and an applied schema. Its fixture transactions roll back, and cleanup assertions check only test-owned records. Offline mapping/configuration tests are selected explicitly as described in `docs/development.md`. No embedded database replaces cloud verification.

Connection reference: https://supabase.com/docs/guides/database/connecting-to-postgres
