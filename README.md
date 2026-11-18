# JSF SSO

JSF Identity signs users in once and asks for consent separately for each application. The two demo clients delegate passwords to the IdP. Each client holds its own confidential client registration and its own server-side session.

| Application | Local address | Responsibility |
| --- | --- | --- |
| JSF Identity | http://127.0.0.1:8080 | Registration, login, consent, client registry, signing keys and tokens |
| Client Portal | http://127.0.0.1:8081 | Portal profile and bearer-protected resource |
| Admin Dashboard | http://127.0.0.1:8082 | Independent dashboard and bearer-protected resource |

The dashboard name grants no administrative privileges. New accounts have the USER role.

## Prerequisites

Use JDK 21, Maven 3.9.9 and a TLS connection to the configured Supabase PostgreSQL Session Pooler. Run `java -version`, `javac -version` and `mvn -version` before building. Spring Boot 3.5.16 runs embedded Tomcat and Spring MVC. Spring Security and custom Jakarta Servlet filters authenticate incoming requests. Only the IdP uses Hibernate and the database.

## Configure the IdP

From the repository root, copy `.env.example` to `.env` only for a new checkout. Preserve any existing configuration. The IdP reads Java properties files. Keep passwords unquoted, double literal backslashes and avoid shell interpolation.

| Property | Value |
| --- | --- |
| DB_URL | Session Pooler JDBC URL for database `postgres`, port 5432, with `sslmode=require` |
| DB_USERNAME | Project-specific pooler username from the Supabase Connect panel |
| DB_PASSWORD | Database password |
| IDP_ISSUER | `http://127.0.0.1:8080` for local development |
| KEY_ENCRYPTION_SECRET | Base64-encoded 32-byte AES key shared by IdP instances using this database |
| SESSION_COOKIE_SECURE | `false` for local loopback HTTP, `true` for HTTPS |

Use the existing wrapping key for a database with an active signing key. Back it up separately from the database. For a new database, provision a cryptographically random 32-byte secret before starting the IdP. Changing the secret without re-encrypting the stored private key prevents startup. Keep the private `jsf_sso` schema outside the Supabase Data API.

## Apply, test and package

Run from the repository root in PowerShell.

```powershell
git check-ignore .env
.\scripts\apply-schema.ps1
mvn -B -ntp test
mvn -B -ntp package
```

On Linux use `bash scripts/apply-schema.sh`. The migration runs transactionally and can be reapplied to a compatible schema. Hibernate validates all mappings at startup. The default test lifecycle connects to Supabase. Persistence tests roll back their fixtures. The concurrency test commits its unique fixture so independent transactions can see it, then removes records for that test subject. The signing-key restart test uses the configured wrapping key. Tests and services share the pooler's connection budget.

## Register and configure both clients

Start the IdP in one PowerShell terminal from the repository root.

```powershell
$env:SESSION_COOKIE_SECURE = 'false'
java -jar idp-server/target/idp-server-0.1.0-SNAPSHOT.jar
```

Open http://127.0.0.1:8080, create an account and sign in. In the developer dashboard register **Client Portal** and **Admin Dashboard** separately. Select **Profile and email**. Register the exact callback for each client.

| Module | Registered callback |
| --- | --- |
| client-portal | http://127.0.0.1:8081/auth/callback |
| admin-dashboard | http://127.0.0.1:8082/auth/callback |

Copy each newly issued client ID and one-time secret to the corresponding module's ignored `.env.client` file. Each client reads only its local configuration when launched from its module directory. Use this layout with that application's actual values.

```properties
IDP_ISSUER=http://127.0.0.1:8080
OAUTH_CLIENT_ID=<generated client ID>
OAUTH_CLIENT_SECRET=<one-time client secret>
OAUTH_REDIRECT_URI=<exact callback from the table>
SESSION_COOKIE_SECURE=false
```

Start each client from the repository root in a separate PowerShell terminal.

```powershell
Set-Location client-portal
java -jar target/client-portal-0.1.0-SNAPSHOT.jar
```

```powershell
Set-Location admin-dashboard
java -jar target/admin-dashboard-0.1.0-SNAPSHOT.jar
```

A rotated client secret takes effect immediately at the IdP. Update the affected backend configuration and restart that client. Client environment files contain no user passwords or database connection settings.

## Verify the SSO journey

1. Open the portal in a fresh browser session and select **Sign in with JSF Identity**. Enter credentials at port 8080 and approve the requested permissions.
2. Confirm that the portal displays the signed-in profile. Follow **Open Admin Dashboard** and sign in. The central session takes the browser directly to a separate consent screen.
3. Deny consent to return unsigned-in, or approve to reach the dashboard. Each application's filter checks the signature, audience, issuer, expiry and online introspection before serving a protected resource.
4. Choose **Local sign out** in the portal. Its refresh family is revoked. The dashboard and central IdP have independent sessions. Signing out at the IdP ends the central session. Previously issued grants have their own revocation lifecycle.

Browser JavaScript keeps the access token in memory. Refresh tokens and client secrets stay on the backend. Authorization codes use S256 PKCE, exact callback matching and single-use state. Refresh-token reuse revokes the family. See [TechSpec.md](TechSpec.md) for HTTP contracts and [Tracker.md](Tracker.md) for verification results.

## Deployment limits

This is a loopback demonstration. Use the same host spelling on all three ports. Put HTTPS in front of production services, configure an explicit issuer and callbacks, and enable secure cookies. Bound in-process rate limits and servlet sessions are per JVM. A restart drops pending consent requests and client sessions. Persistent users, signing keys and grant records remain in PostgreSQL. Protected client requests require a reachable IdP for introspection. Budget database connections, manage backups and encryption secrets, and establish operational key rotation and expired-record retention before wider deployment.
