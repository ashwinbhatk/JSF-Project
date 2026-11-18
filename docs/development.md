# Supabase Collaborator Setup

## Prerequisites

Install JDK 21 and Apache Maven 3.9.9 outside the repository and place their bin directories on PATH. Verify `java -version`, `javac -version`, and `mvn -version`. No local database server, psql, or Supabase CLI is required. The three Spring Boot 3.5.16 modules and their ports remain unchanged.

Use Supabase project `gudvqabmairihgogjhkv`. In its Connect panel, select Session Pooler and copy its host on port 5432. Use the database password, not a browser API key. The JDBC URL uses database `postgres` and `sslmode=require`. Application tables live in private schema `jsf_sso`, separate from Supabase-managed tables. Do not add this schema to the Data API's exposed schemas.

## Configure the checkout

From the repository root on Linux:

```bash
cp .env.example .env
chmod 600 .env
```

On Windows PowerShell:

```powershell
Copy-Item .env.example .env
notepad .env
```

Copy only when `.env` does not already exist, or the command will overwrite local settings. Replace `<POOLER_HOST>` in `DB_URL` and fill `DB_PASSWORD`. The provided username is `postgres.gudvqabmairihgogjhkv`. Keep the file private and untracked. Check with `git check-ignore .env` and `git ls-files .env`; the latter must print nothing.

`.env` is loaded as Java properties, not as a shell script. Do not use `export`, quotes around values, or PowerShell assignments. Save as UTF-8 without BOM. A literal backslash must be written as `\\`; ordinary `$`, `#`, and `=` characters inside the value do not require shell escaping. Avoid `${...}` in file-based secrets because Spring treats that as a placeholder; provide such secrets through process environment variables. Never source or execute `.env`.

The IdP automatically imports `.env` from its current directory and parent directory. Maintain one root `.env` and start from the repository root or `idp-server/`. Process environment variables take precedence. Set `SESSION_COOKIE_SECURE=false` only for loopback HTTP demos. Future signing and client secrets remain empty until their corresponding milestones configure them.

## Apply the schema after the credential checkpoint

Linux, from any current directory:

```bash
bash /path/to/JSF-Project/scripts/apply-schema.sh
```

Windows PowerShell, from the repository root:

```powershell
.\scripts\apply-schema.ps1
```

If your PowerShell policy blocks local scripts, use the equivalent Maven command directly instead of changing machine policy:

```powershell
mvn -B -ntp -f idp-server/pom.xml '-DskipTests' compile exec:java
```

The Linux script uses the same Maven command. Both change to the repository root and use the `SchemaApply` JDBC utility to load `.env`, connect with TLS, acquire an advisory lock, and execute V001 in a transaction. Credentials are not command-line arguments. The JDBC driver version is managed by the Spring Boot BOM. The utility never starts the IdP web application.

V001 creates the private schema, ten tables, constraints, and indexes if absent. Reapplying a compatible installation does not remove records. `IF NOT EXISTS` does not repair schema drift; review incompatible objects and create an explicit follow-up migration. Never drop shared tables to make validation pass. A connection loss during commit can have an uncertain outcome, so inspect state before retrying; compatible reapplication is safe.

## Compile and test

Before filling credentials, compile all production and test sources without contacting the database:

```bash
mvn -B -ntp test-compile
```

Run only offline mapping and utility tests with:

```bash
mvn -B -ntp "-Dtest=PersistenceMappingTest,DatabaseSettingsTest,SchemaApplyTest" -Dsurefire.failIfNoSpecifiedTests=false test
```

These tests boot Hibernate mappings with the PostgreSQL dialect, compile repository queries, check file/environment loading, and verify schema-runner commit/rollback handling. They do not establish that cloud schema validation passes. Add Maven `-o` only after dependencies and plugins have already been downloaded.

After `.env` is filled and V001 applied:

```bash
mvn -B -ntp test
mvn -B -ntp package
```

The default `test` phase explicitly includes `PersistencePostgresIT`. Missing credentials or an unavailable database cause failure, not a silently skipped integration suite. All ten repositories participate in the grant-graph test. Test fixtures have unique identifiers, every test transaction rolls back, and after-transaction checks confirm no test-owned users or signing keys remain. No existing key is modified, and no shared table is truncated. Identity sequence gaps from rolled-back inserts are expected. Run one integration suite per checkout at a time; shared application writes can still contend on global uniqueness constraints.

Hikari's default IdP pool is limited to 5 connections with 1 minimum idle connection. Integration tests use a pool of 1. Each teammate's IdP has its own pool; stop unused processes to avoid exhausting shared connections.

## Run all three modules

Package first, then use separate terminals from the repository root:

```bash
java -jar idp-server/target/idp-server-0.1.0-SNAPSHOT.jar
java -jar client-portal/target/client-portal-0.1.0-SNAPSHOT.jar
java -jar admin-dashboard/target/admin-dashboard-0.1.0-SNAPSHOT.jar
```

These same commands work in PowerShell. The IdP binds to `127.0.0.1:8080`, the portal to 8081, and the dashboard to 8082. Alternatively, from each module directory use `mvn spring-boot:run`; the IdP then loads `../.env` automatically. The two clients have no database driver or JPA dependency.

At the current persistence checkpoint all routes deliberately deny access. OAuth handlers, password login, custom JWT filters, and frontends remain subsequent milestones. Startup alone is not evidence of a working SSO flow.

## Git and transaction rules

```bash
git config user.name "Ashwin Bhat K"
git config user.email "ashwinbhatk00@gmail.com"
git config core.autocrlf input
```

Keep `.env`, private Maven settings, and installed runtimes outside Git. Wait for the credential checkpoint and passing cloud verification before committing the migration. Update `Tracker.md` and push each milestone before starting the next.

Services own transactions. Authorization code exchange locks its row. Refresh resolves the family ID, locks that family, and then locks its refresh row. Bulk family revocation increments optimistic versions and clears managed state. These operations remain inside the IdP and are not replaced by Supabase Auth.

Connection documentation: https://supabase.com/docs/guides/database/connecting-to-postgres
