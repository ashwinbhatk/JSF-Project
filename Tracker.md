# JSF SSO Milestone Tracker

Last updated: 2026-11-18.

## Current status

V001 is applied to Supabase project `gudvqabmairihgogjhkv`. Both applications of the migration succeeded. The full Maven reactor passed, including eight live persistence tests in the private `jsf_sso` schema. Milestone 1 foundation is `d03ba35`. Milestone 5 implementation verified.

## Part 1 - Supabase persistence migration

- [x] Audit the repository and preserve the three-module architecture.
- [x] Configure the required Git identity and `core.autocrlf=input`.
- [x] Replace the IdP database driver with BOM-managed PostgreSQL JDBC.
- [x] Update `.env.example` and create ignored root `.env` with placeholder host and empty password.
- [x] Import root or parent `.env` automatically and keep environment-variable precedence.
- [x] Configure the requested Hikari pool sizes, timeouts, lifetime, and keepalive.
- [x] Keep Hibernate schema validation and disable automatic DDL updates.
- [x] Rewrite V001 as PostgreSQL DDL for all ten tables, preserving constraints and indexes.
- [x] Use transactional schema application with an advisory lock and compatible-schema idempotency.
- [x] Audit entities, composite key, and signing-key query for PostgreSQL types.
- [x] Provide Linux and PowerShell JDBC schema wrappers requiring no database CLI.
- [x] Include `PersistencePostgresIT` in default `mvn test` execution.
- [x] Use rollback fixtures with cleanup assertions and no mutation of existing signing keys.
- [x] Update all eight specifications and collaborator onboarding documentation.
- [x] Reconfirm full-reactor `mvn test-compile` after final edits.
- [x] Pass offline PostgreSQL mapping and schema-utility tests.
- [x] Complete final secret, punctuation, and obsolete-dialect scans.
- [x] Owner fills Session Pooler host and password in `.env` and confirms readiness.
- [x] Apply V001 to Supabase, reapply it, and verify compatibility/idempotency.
- [x] Run `mvn test`, including the live PostgreSQL suite, and confirm fixture cleanup.
- [x] Commit the verified migration with the required author and committer.
- [x] Push to `origin main` and verify remote commit identity.

The project owner supplied the connection settings in the ignored root `.env`.

## Milestone 1 - Persistence foundation

- [x] Parent POM, Java 21, Spring Boot 3.5.16, and three executable modules.
- [x] Ten entities and repositories, composite client-scope key, and lock queries.
- [x] Configuration and versioned migration updated for Supabase PostgreSQL.
- [x] Keep client modules free of JPA and database drivers.
- [x] Validate the complete schema and grant graph against Supabase after credentials are supplied.
- [x] Complete migration publication before starting Milestone 2.

Milestone 2 replaced the persistence-stage deny-all configuration with separate browser and bearer security chains.

## Milestone 2 - Authentication, keys, and filters

- [x] BCrypt registration and login with input validation and rate limiting.
- [x] Session rotation, CSRF, logout, and separate cookie names.
- [x] Encrypted RSA private-key persistence and RS256 signing/verification.
- [x] Custom JWT filters in all three modules and explicit chain order.
- [x] Issuer, audience, expiry, scope, and revocation validation contract.
- [x] Negative filter tests and key restart verification.
- [x] Tracker updated, milestone committed, and pushed.

## Milestone 3 - OAuth and client registry

- [x] Authorize validation and bounded pending requests.
- [x] Consent approval/denial and persisted decisions.
- [x] PKCE and atomic single-use code exchange.
- [x] Refresh rotation and committed family revocation on reuse.
- [x] Revocation, introspection, and public JWKS endpoints.
- [x] Client owner enforcement, redirect validation, secret rotation, disable behavior.
- [x] Concurrent replay and negative protocol tests against Supabase PostgreSQL.
- [x] Tracker updated, milestone committed, and pushed.

## Milestone 4 - IdP frontend

- [x] Login and registration screens.
- [x] Dynamic consent and error screens.
- [x] Developer dashboard and one-time secret handling.
- [x] Loading, error, expiry, and network-failure states.
- [x] Keyboard, responsive, and safe rendering verification.
- [x] Tracker updated, milestone committed, and pushed.

## Milestone 5 - Clients and delivery

- [x] Portal OAuth backend and frontend.
- [x] Dashboard OAuth backend and frontend.
- [x] Session-bound state, PKCE, refresh, and local logout in both clients.
- [x] Protected resources and cross-application audience isolation.
- [x] Real portal login and consent followed by dashboard SSO without password re-entry.
- [x] Denial, expiry, revocation, logout, outage, and restart tests.
- [x] README build/run/setup documentation and production limitations.
- [x] Full regression verification with recorded outcomes.
- [x] Tracker updated, milestone committed, and pushed.

## Verification ledger

Verification on 2026-11-18 used Eclipse Temurin 21.0.13 and Maven 3.9.9.

| Check | Result |
| --- | --- |
| PowerShell schema runner | Two successful transactional executions of V001 against Supabase |
| Reactor `mvn test` | All four projects passed. 14 tests, zero failures, errors or skips |
| `PersistencePostgresIT` | Eight tests passed with Hibernate validation and fixture rollback checks |
| Repository hygiene | Root `.env` ignored and untracked |

Milestone 2 passed all 17 reactor tests. A second JVM decrypted the persisted key and issued a valid token. Both client filters rejected expired, modified, revoked, wrong-issuer, and wrong-audience tokens.

Milestone 3 passed the reactor and a focused HTTP registry suite. Two parallel exchanges produced one grant. Simultaneous refreshes produced one successor and committed family revocation. Supabase checks also covered callback rejection, PKCE mismatch, denial, owner-only access, secret rotation and stale edits.

Milestone 4 passed reactor packaging and 19 tests. Headless Edge exercised keyboard registration and login, registry creation, one-time secret dismissal, expired consent and network errors. Sign-in and dashboard layouts fit 360, 768 and 1440 pixel viewports.

Milestone 5 passed a clean reactor package with 19 tests and zero failures, errors or skips. Headless Edge signed into the portal, denied then approved dashboard consent without another password prompt, and loaded both protected profiles. Cross-client tokens and unbound callback state were rejected. Refresh produced a new token and portal logout revoked its family while the dashboard continued working. Stopping the IdP denied access. Restart restored verification with the same public key and cleared the central session. Restarting the dashboard cleared its local session. All three test JVMs were stopped after verification.
