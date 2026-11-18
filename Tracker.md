# JSF SSO Milestone Tracker

Last updated: 2026-11-18.

## Current status

Milestone 0 is in progress. All eight specification documents are authored and checked. This local documentation commit records the completed blueprint and open setup blockers; it does not claim milestone completion. No application source or Maven POM has been created. Required runtime binaries are installed outside the repository at `/workspace/jsf-toolchain`. Database initialization succeeded, but server startup is blocked by the execution environment's Unix socket restriction. The requested database and accounts are not yet created. Remote publication requires command-line Git authentication.

## Milestone 0 - Blueprint and governance

- [x] Initialize repository on `main`.
- [x] Configure local author name and email.
- [x] Configure required GitHub origin.
- [x] Install Temurin JDK 21.0.13+9 outside the repository.
- [x] Install Maven 3.9.9 outside the repository.
- [x] Install MySQL Community Server 8.4.6 and its libaio dependency outside the repository.
- [x] Initialize MySQL data directory outside the repository.
- [ ] Start MySQL on `127.0.0.1:3306`.
- [ ] Create `jsf_sso` with `utf8mb4` and `utf8mb4_unicode_ci`.
- [ ] Create `jsf` accounts for `127.0.0.1` and `localhost` with requested grants.
- [ ] Verify authenticated TCP connection, charset/collation, and both account grants.
- [x] Author `PRD.md`.
- [x] Author `TechSpec.md`.
- [x] Author `AppFlow.md`.
- [x] Author `Design.md`.
- [x] Author `Schema.md`.
- [x] Author `ImplementationPlan.md`.
- [x] Author `Tracker.md`.
- [x] Author `Rules.md`.
- [x] Add repository ignore rules for local files, secrets, and build outputs.
- [x] Verify documentation consistency, required files, punctuation, and staged contents.
- [x] Commit documentation with the required author and committer.
- [ ] Push Milestone 0 and verify remote commit identity.

### Environment evidence

| Check | Observed result |
| --- | --- |
| `javac -version` | `javac 21.0.13` |
| `mvn -version` | Apache Maven 3.9.9 using Temurin Java 21.0.13 |
| `mysqld --version` | MySQL Community Server 8.4.6 |
| MySQL initialization | Completed successfully |
| MySQL startup | Failed: `Can't start server: UNIX Socket : Operation not permitted` |
| Elevated startup request | Rejected because sandbox approval requests are disabled |
| Database/user creation attempt | Failed to connect; no successful creation claimed |
| Git remote read | Command-line HTTPS authentication unavailable |
| Connected repository metadata | Repository is private, empty, and grants the connected account push access |

Environment activation script: `/workspace/jsf-toolchain/env.sh`. It is outside Git. The initialized MySQL root account has not yet been secured because startup is blocked. Secure it before normal database operation; do not expose this data directory through a public listener.

### Open blockers

1. An execution context permitting MySQL to bind its required socket is needed. No application-stack substitution is proposed.
2. Authenticated command-line Git access is needed to publish locally authored commits while preserving the exact author and committer identity. Connected repository access alone does not establish Git CLI credentials.

## Milestone 1 - Modules and persistence

- [ ] Parent POM, Java 21 release target, Spring Boot 3.5.16 dependency management.
- [ ] Three runnable modules and required ports.
- [ ] MySQL configuration and explicit migration.
- [ ] All ten schema tables mapped to entities/repositories.
- [ ] Unique constraints, foreign keys, status checks, and indexes verified.
- [ ] Reactor build, packaging, and Hibernate validation against MySQL.
- [ ] Tracker updated, milestone committed, and pushed.

## Milestone 2 - Authentication, keys, and filters

- [ ] BCrypt registration and login with input validation and rate limiting.
- [ ] Session rotation, CSRF, logout, and separate cookie names.
- [ ] Encrypted RSA private-key persistence and RS256 signing/verification.
- [ ] Custom JWT filters in all three modules and explicit chain order.
- [ ] Issuer, audience, expiry, scope, and revocation validation contract.
- [ ] Negative filter tests and key restart verification.
- [ ] Tracker updated, milestone committed, and pushed.

## Milestone 3 - OAuth and client registry

- [ ] Authorize validation and bounded pending requests.
- [ ] Consent approval/denial and persisted decisions.
- [ ] PKCE and atomic single-use code exchange.
- [ ] Refresh rotation and committed family revocation on reuse.
- [ ] Revocation, introspection, and public JWKS endpoints.
- [ ] Client owner enforcement, redirect validation, secret rotation, disable behavior.
- [ ] Concurrent replay and negative protocol tests against MySQL.
- [ ] Tracker updated, milestone committed, and pushed.

## Milestone 4 - IdP frontend

- [ ] Login and registration screens.
- [ ] Dynamic consent and error screens.
- [ ] Developer dashboard and one-time secret handling.
- [ ] Loading, error, expiry, and network-failure states.
- [ ] Keyboard, responsive, and safe rendering verification.
- [ ] Tracker updated, milestone committed, and pushed.

## Milestone 5 - Clients and delivery

- [ ] Portal OAuth backend and frontend.
- [ ] Dashboard OAuth backend and frontend.
- [ ] Session-bound state, PKCE, refresh, and local logout in both clients.
- [ ] Protected resources and cross-application audience isolation.
- [ ] Real portal login and consent followed by dashboard SSO without password re-entry.
- [ ] Denial, expiry, revocation, logout, outage, and restart tests.
- [ ] README build/run/setup documentation and production limitations.
- [ ] Full regression verification with recorded outcomes.
- [ ] Tracker updated, milestone committed, and pushed.

## Verification ledger

Documentation checks on 2026-11-18: all eight required files exist, are nonempty UTF-8, end with newlines, contain no prohibited punctuation, and have balanced code fences. Contract review covers all three ports, ten schema tables, exact redirect matching, unique active signing keys, and committed refresh-reuse revocation. No Java source or Maven POM exists. The staged set consists only of the eight specifications and `.gitignore`; no runtime files or uploaded source material is included. No application tests have been run because application implementation has not started.
