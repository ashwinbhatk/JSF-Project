# JSF SSO Engineering Standards

## Architecture

- Maintain exactly `idp-server`, `client-portal`, and `admin-dashboard` as executable Maven modules, with ports 8080, 8081, and 8082 respectively.
- Use Java 21, Spring Boot 3.5.16, Jakarta Servlet API, embedded Tomcat, Spring MVC, Spring Security, Spring Data JPA/Hibernate, and Supabase PostgreSQL.
- Use HTML5, CSS3, and vanilla JavaScript. Do not introduce a SPA framework or a fourth shared application module.
- The IdP owns credentials and persistence. Neither client stores user passwords, password hashes, database credentials, or local credential authentication logic.
- Obtain explicit approval before any required stack or architectural deviation. Fix ordinary defects within the approved design without changing these boundaries.

## Naming and layering

Use root package `com.ashwin.jsf`. Module packages are `idp`, `portal`, and `admin`. Within each, separate `config`, `controller`, `service`, `security`, `dto`, and, where relevant, `entity` and `repository`. Use PascalCase types, camelCase members, and UPPER_SNAKE_CASE constants. Database identifiers are the exact snake_case names in `Schema.md`.

Controllers parse requests and map responses. Services enforce business rules, ownership, and transactions. Repositories access persistence. Filters authenticate requests before controllers. Do not serialize JPA entities directly, access repositories from frontend controllers for business logic, or hide transaction behavior in utility classes. Use constructor injection and explicit immutable DTOs.

Use four-space Java indentation, UTF-8 encoding, LF newlines, and descriptive names. Comments explain invariants or non-obvious reasoning. Markdown uses ordinary hyphen punctuation; the U+2014 character is prohibited in all project files and commit messages.

## Security pipeline

Document chain matchers and filter order. The custom Jakarta JWT filter runs after security-context setup and before authorization and `DispatcherServlet`. Register it only once. Session-authenticated mutations require CSRF. Stateless bearer endpoints do not accept session cookies as a substitute for the bearer token. Protocol endpoints require their specified client authentication and parameter validation.

JWT validation must include RS256 allowlisting, issuer, audience, signature, required claims, expiry, account/client status, and revocation. Fail closed if validation dependencies are unavailable. Return 401 for unauthenticated API access and 403 for authenticated insufficient privileges. Never redirect JSON API callers to login.

## Credential and key handling

- BCrypt-hash passwords and client secrets; validate password byte length before hashing.
- Use secure random values for state, PKCE verifiers, authorization codes, and refresh tokens.
- Persist only digests of codes and tokens. Encrypt RSA private keys at rest with an external encryption secret.
- Never log authorization headers, passwords, client secrets, raw codes, tokens, session IDs, or private keys.
- Never store tokens in browser localStorage or sessionStorage. Refresh tokens remain server-side.
- Use exact registered callbacks and session-bound, single-use OAuth state. Never redirect to unvalidated URLs.
- Escape user content through text rendering. Avoid inline scripts and permissive CORS.
- Do not grant an administrator role based on an application name, query parameter, or user-supplied registration field.

## Persistence and concurrency

All persistence changes must match `Schema.md` and versioned migration SQL. Use Hibernate validation, not automatic schema updates. Use UTC timestamps and explicit expirations. Lock rows in consistent order, family before refresh token. Code consumption and token issuance are atomic. Refresh-reuse revocation must survive the error response and must not be rolled back by exception handling.

Retain replay evidence until its family expires. Disable and revoke rather than cascading deletion of security history. Avoid unbounded queries, result sets, and in-memory rate-limit entries.

## Errors and observability

OAuth endpoints use protocol errors; ordinary APIs use `{error,message,requestId}`. User-visible messages contain no exception stack, SQL, secret, or filesystem path. Logs include request ID, route, outcome, and safe identifiers. Return generic credential failure messages and bound retry behavior. Network calls have explicit timeouts. No silent success when revocation or persistence fails.

## Tests and verification

Use focused unit tests, MVC/filter tests, PostgreSQL integration tests, and end-to-end multi-port verification. Test negative security paths and concurrent replay, not only successful requests. Do not replace PostgreSQL verification with an in-memory engine. Record actual results in `Tracker.md`; unchecked or blocked work remains unchecked.

## Git and repository hygiene

Repository: `https://github.com/ashwinbhatk/JSF-Project`.

Every commit uses both author and committer `Ashwin Bhat K <ashwinbhatk00@gmail.com>`. Use concise imperative milestone messages such as `docs: define Milestone 0 SSO blueprint`. Commit and push each milestone before beginning the next. Include `Tracker.md` in every milestone commit. Do not amend published history or force-push without explicit authorization. Never add contribution trailers.

Keep runtime downloads, logs, generated build outputs, local uploads, private key material, credentials, and local configuration out of Git. Stage explicit paths and inspect the diff before committing. Keep toolchain installations outside the repository directory. If a credential is accidentally exposed, revoke it and remove it from tracking; deleting its current file does not remove history.

## Specification governance

Before changing behavior, update the affected contract, flow, schema, or design document in the same milestone. Keep the product requirement IDs traceable to verification. Do not mark blocked milestones complete. README setup instructions must describe the actual tested setup and distinguish local demonstration settings from production requirements.

## Shared cloud database rules

Use only the approved Supabase project through its Session Pooler. Keep credentials in untracked root `.env` or process environment variables. Never commit `.env`, print its contents, or expose database credentials to either client frontend. Configure `core.autocrlf=input` locally.

Application tables belong to private schema `jsf_sso` in database `postgres`. Do not modify Supabase-managed schemas or expose identity tables to anonymous browser access. Schema application is explicit, transactional, and idempotent for compatible installations. Hibernate must validate rather than alter shared schema.

Integration tests run inside rollback transactions and use unique fixture IDs. Never truncate tables, reset sequences, remove another developer's records, or modify existing active signing keys. Check only fixture-owned records during cleanup verification. Identity sequence gaps after rolled-back tests are expected.
