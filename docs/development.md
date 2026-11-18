# Milestone 1 Development Setup

## Prerequisites

Use JDK 21, Maven 3.9.9, and MySQL Community Server 8.4.6. Keep installed runtimes, Maven settings, database data, and credentials outside the repository. Java 21 and Maven 3.9 or newer are enforced by the parent build. An execution environment must permit MySQL's Unix socket and loopback TCP listener.

The database administrator must create `jsf_sso` using `utf8mb4` and `utf8mb4_unicode_ci`, create the requested `jsf` accounts for `127.0.0.1` and `localhost`, and grant them privileges on `jsf_sso.*`. The agreed development password is supplied locally and is not committed. Secure the initial MySQL root account before normal use. Bind the development database to `127.0.0.1:3306`.

## Initial schema

Create a mode-600 MySQL client option file outside the repository containing a `[client]` section with `user=jsf` and the local `password` setting. Set `MYSQL_CONFIG_FILE` to its absolute path. Then run:

```bash
bash scripts/apply-schema.sh
```

The script requires an empty `jsf_sso` schema and applies `V001__identity_schema.sql` exactly once. MySQL DDL commits implicitly. If migration fails partway through, inspect the schema before retrying; the script will refuse to overwrite existing tables. Do not delete an existing database to make this check pass.

Hibernate uses `ddl-auto=validate`; application startup does not apply or repair migrations. The SQL file is the authority for indexes, check constraints, collations, and foreign-key deletion behavior. JPA mappings provide associations and locking semantics.

## Build and verify

```bash
mvn -B -ntp verify
```

The default build compiles and packages all three executable applications and boots the Hibernate mappings to validate repository HQL without a database connection. This is not MySQL integration verification.

For database verification, export `DB_USERNAME=jsf`, the local `DB_PASSWORD`, and optionally `DB_URL` for the specified local database. After the migration, run:

```bash
mvn -B -ntp -Pmysql-it verify
```

This profile runs `PersistenceMySqlIT` against real MySQL without an embedded replacement. It fails when MySQL is unavailable or Hibernate schema validation fails. Tests use rollback transactions and cover the grant graph, digest/time round trips, lock queries, unique constraints, role checks, restricted deletion, exact callbacks, and signing-key constraints. Do not run tests against a production database.

## Run the application skeletons

```bash
java -jar idp-server/target/idp-server-0.1.0-SNAPSHOT.jar
java -jar client-portal/target/client-portal-0.1.0-SNAPSHOT.jar
java -jar admin-dashboard/target/admin-dashboard-0.1.0-SNAPSHOT.jar
```

Run each command in a separate terminal. The IdP requires configured database credentials and the migrated schema. The two clients have no JPA or MySQL dependency. All three bind to loopback on their fixed ports. Session cookies are secure by default; set `SESSION_COOKIE_SECURE=false` only for loopback HTTP demonstration.

At Milestone 1 all routes deliberately deny access, and no local password account is auto-generated. Authentication, protocol handlers, JWT filters, and frontends are implemented in subsequent milestones. A successful skeleton startup does not establish a working SSO flow.

## Transaction ownership

Services in subsequent milestones must own transactions. Code exchange calls the authorization-code repository's pessimistic lock inside its transaction. Refresh first resolves the family ID without a lock, then locks the family, then the refresh row. Family revocation bulk updates increment optimistic versions and clear managed state to prevent stale entities being reused. Repository methods do not independently commit partial OAuth operations.

## Workspace proxy

If the development environment requires a proxy, configure Maven using a private settings file outside this repository and invoke `mvn -s /absolute/path/settings.xml`. Trust only the environment's configured certificate authority in the local JDK. Do not disable TLS validation or commit proxy credentials.
