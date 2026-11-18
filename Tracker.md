# JSF SSO Milestone Tracker

Last updated: 2026-11-18.

## Current status

Milestone 0 documentation is published: remote `main` was verified at `a7eb746c079fcf7c67cb76aaea75729f3705687d`, with the required author and committer. Milestone 1 implementation is present and the default reactor build passes. MySQL integration verification and Milestone 1 publication remain blocked, so Milestones 2 through 5 have not started.

Workspace maintenance removed the earlier toolchain and database files. JDK 21.0.13 and Maven 3.9.9 have been restored outside the repository. No MySQL server listens on port 3306, and Unix socket creation is still denied. Historical installation checkmarks below record earlier completed actions, not current database availability.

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
- [x] Push Milestone 0 and verify remote commit identity.

### Historical Milestone 0 environment evidence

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
| Initial repository metadata | Repository was private and empty; publication has since been verified |

Current Java/Maven activation script: `/workspace/jsf-toolchain/env.sh`, outside Git. The earlier MySQL data directory was removed by workspace maintenance. Recreate and secure the database in an execution environment that permits its required socket before running persistence verification.

### Open blockers

1. An execution context permitting MySQL to bind its required socket is needed. No application-stack substitution is proposed.
2. Authenticated command-line Git access is needed to publish locally authored commits while preserving the exact author and committer identity. Connected repository access alone does not establish Git CLI credentials.

## Milestone 1 - Modules and persistence

- [x] Parent POM, Java 21 release target, Spring Boot 3.5.16 dependency management.
- [x] Three executable JAR modules with ports 8080, 8081, and 8082 configured.
- [x] MySQL environment configuration and explicit V001 migration.
- [x] All ten schema tables mapped to entities/repositories, including composite client-scope key.
- [x] Optimistic versioning and code/family/refresh pessimistic lock queries.
- [x] Migration coverage reviewed against documented columns, types, constraints, and indexes.
- [x] Reactor compilation and packaging of all three applications.
- [x] Hibernate mapping boot and HQL validation test passes without database substitution.
- [x] Client JAR startup on 8081 and 8082; protected requests return 401.
- [x] Confirm demo JARs contain no MySQL driver, Hibernate ORM, or Spring Data JPA.
- [x] Author eight real-MySQL integration checks and fail explicitly when MySQL is unavailable.
- [ ] Apply migration to MySQL and validate schema through Hibernate.
- [ ] Verify constraints, digest/time round trips, and locking queries against MySQL.
- [x] Update tracker and commit the implementation checkpoint under the required identity.
- [ ] Push Milestone 1 to `origin main` and verify remote identity.

The initial deny-all security configuration is a temporary closed boundary for this milestone. No login, credential account, OAuth protocol endpoint, custom JWT filter, or frontend has been claimed complete. See `docs/development.md` for schema and test commands.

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

Documentation checks on 2026-11-18: all eight required files exist, are nonempty UTF-8, end with newlines, contain no prohibited punctuation, and have balanced code fences. Contract review covers all three ports, ten schema tables, exact redirect matching, unique active signing keys, and committed refresh-reuse revocation. At that documentation checkpoint no Java source or Maven POM existed, and only the eight specifications and `.gitignore` were committed.


### Milestone 1 verification on 2026-11-18

| Check | Result |
| --- | --- |
| Remote `main` | Confirmed `a7eb746`, exact required author and committer |
| Runtime | JDK 21.0.13 and Maven 3.9.9 restored and verified |
| MySQL TCP connection | Refused at `127.0.0.1:3306` |
| Unix socket prerequisite | Creation denied with `Operation not permitted` |
| `mvn -B -ntp verify` with private proxy settings | PASS; all four reactor projects successful, three executable JARs |
| `PersistenceMappingTest` | PASS; 1 test, 0 failures, 0 errors, 0 skipped |
| `mvn -B -ntp -Pmysql-it verify` with database environment | BLOCKED; 8 integration-test context errors caused by MySQL connection refusal |
| Client startup smoke checks | PASS; 8081 and 8082 return HTTP 401 for `/api/protected` |
| Client dependency inspection | PASS; no MySQL driver, Hibernate ORM, or Spring Data JPA |
| Migration/schema comparison | PASS for ten table definitions and documented column types, unique constraints, foreign keys, and indexes; not a database execution test |
| POM parsing, shell syntax, punctuation | PASS |
| Command-line Git access | No HTTPS credentials available; remote reads through the connected account do not authenticate the CLI |

Maven required the existing workspace proxy and its configured CA certificate. Those settings are stored outside the repository; TLS verification remains enabled. No framework, database, or architecture substitution was made. The MySQL test failure must be resolved and rerun before marking Milestone 1 complete.
