# JSF SSO Implementation Plan

## Execution rules

Complete milestones sequentially. Each milestone includes its code or documentation, meaningful validation, and a contemporaneous `Tracker.md` update in a dedicated commit. Push that commit before beginning the next milestone. Never batch all milestone commits at delivery. When verification or publication is blocked, record the exact evidence and keep the milestone open.

No Java source or POM is created before Milestone 0 publication. Preserve the approved three-module layout and stack. A necessary architectural or stack change requires explicit approval before implementation. Routine fixes within this design do not alter that gate.

## Milestone 0 - Blueprint and governance

Deliverables:

- Initialize Git with `Ashwin Bhat K <ashwinbhatk00@gmail.com>` for author and committer, and the required GitHub origin.
- Install Java 21 and Maven 3.9.9 outside the repository when absent; use the shared Supabase PostgreSQL project for persistence.
- Configure the Supabase Session Pooler URL and credentials in untracked `.env`; use database `postgres` and private application schema `jsf_sso`.
- Author `PRD.md`, `TechSpec.md`, `AppFlow.md`, `Design.md`, `Schema.md`, `ImplementationPlan.md`, `Tracker.md`, and `Rules.md`.
- Ignore local uploads, environment configuration, runtime outputs, and secret files.

Verification: `javac -version` and `mvn -version`; actual authenticated TLS connection to Supabase; verify the private application schema; review document consistency; scan punctuation; inspect the staged file list and commit identity. Commit and push documentation before writing application code.

## Milestone 1 - Maven modules and persistence

Deliverables:

- Parent POM with Java 21, Spring Boot 3.5.16, and exactly three executable modules.
- Application entry points and port mappings 8080, 8081, 8082.
- IdP PostgreSQL configuration, explicit first migration, entity mappings, repositories, and transaction boundaries from `Schema.md`.
- No database dependencies or password fields in demo clients.
- Environment examples containing variable names and development instructions, never real deployment secrets.

Verification: compile the full reactor; package all three JARs; apply migration to PostgreSQL; start IdP with Hibernate validation; test unique, foreign-key, and status constraints against PostgreSQL. Record the actual command and outcome. Commit and push.

## Milestone 2 - Authentication, keys, and filters

Deliverables:

- IdP registration/login/logout, BCrypt validation, session rotation, CSRF, bounded rate limiting, and safe DTOs.
- RSA key bootstrap and encryption, RS256 encode/decode, issuer/audience/expiry validation, and public-key serialization.
- Custom Jakarta Servlet JWT filter in each module, with deterministic chain order and no duplicate registration.
- Scope/role mapping and distinct cookie names.
- Revocation lookup contract with IdP storage checks; client introspection transport can be tested against controlled responses until Milestone 3 provides its endpoint.

Verification: password hashes differ from input; generic login failure; session fixation protection; CSRF rejection; key persistence across restart; no private JWK fields; forged, expired, wrong-issuer, wrong-audience, and missing JWTs rejected before controllers. Protected routes must fail closed while issuance is not yet exposed. Commit and push.

## Milestone 3 - OAuth and client registry

Deliverables:

- Validated authorization requests, pending-session storage, dynamic consent data, atomic code consumption, and PKCE.
- Token exchange, refresh rotation with family reuse revocation, authenticated revocation and introspection, JWKS.
- Session-protected registry with owner enforcement, one-time secrets, exact callbacks, and client disable behavior.
- OAuth errors distinct from internal application errors, no-store headers, and redacted diagnostics.

Verification against PostgreSQL: code replay and concurrent exchange; expired code; wrong client, URI, and verifier; denied consent; refresh race/reuse; client and user disable; revocation; untrusted redirect rejection; registry cross-user access denied. Test transaction rollback boundaries to ensure reuse revocation is committed. Commit and push.

## Milestone 4 - IdP frontend

Deliverables:

- Login, registration, consent, developer dashboard, and local error pages using plain HTML/CSS/JS.
- Safe pending-request preservation, CSRF bootstrap and refresh after login, loading and validation states.
- Client creation/editing, one-time secret display, rotation confirmation, and disable confirmation.
- Responsive design and accessibility behavior from `Design.md`.

Verification: keyboard-complete journeys; viewports 360/768/1440 px; 200% zoom; error and expired-session states; client names rendered as text; no credentials in logs, URLs, or browser persistent storage; no missing assets or browser errors. Commit and push.

## Milestone 5 - Demo clients and end-to-end delivery

Deliverables:

- Independent confidential OAuth clients, callbacks, memory-only browser access tokens, backend refresh, local logout, and protected resources.
- Separate plain HTML/CSS/JS frontends with cross-links for SSO testing.
- `README.md` with portable environment activation, Supabase configuration, schema setup, client registration, secrets, build/test/run commands, port map, logout semantics, and known operational limits.
- Automated regression coverage and recorded real multi-port verification.

Verification: start all three JARs connected to Supabase; register user; sign in to portal; approve consent; fetch protected profile; sign in to dashboard without entering credentials again; approve its consent; verify audience isolation. Exercise denial, refresh, revocation, logout, expired sessions, IdP outage, and malicious callback attempts. Restart services to verify persistent users/keys and expected loss of in-memory sessions. Mark only verified items complete, then commit and push.

## Test responsibility matrix

| Layer | Primary checks |
| --- | --- |
| Domain and services | Validation, time boundaries, BCrypt, key encoding, canonical scopes |
| MVC and filters | Status codes, CSRF, bearer errors, security context, no controller execution on invalid JWT |
| PostgreSQL | Constraints, migration compatibility, row locks, replay behavior, committed revocation |
| Browser | Redirect chain, central session reuse, consent, accessibility, secret handling |
| Three-process integration | Audience isolation, JWKS, introspection, outage behavior, refresh and logout |

## Completion standard

An implementation passes only when behavior is exercised, not merely when files exist. Record failures honestly. Do not substitute SQLite, H2, another Java version, another framework, or browser-only OAuth for an unavailable required component. Resolve execution access independently of application design.

## Approved persistence migration checkpoint

The switch to Supabase PostgreSQL is authorized. Complete the affected configuration, schema, entity, test, script, and documentation changes first. Run `mvn test-compile` and offline checks, then pause for the project owner to fill the Session Pooler host and password in `.env`. Do not contact or mutate the cloud database before that confirmation.

After confirmation, apply V001, reapply to confirm idempotency, and run `mvn test` including PostgreSQL integration checks. Record results, commit the migration under the required identity, and push before Milestone 2. Keep the milestone open if credentials, connectivity, tests, or publication fail. All remaining stack and module boundaries remain unchanged.
