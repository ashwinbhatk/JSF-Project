# JSF SSO Product Requirements

## Purpose

Deliver a centralized identity provider and two independent demonstration applications. A user registers once, authenticates at the identity provider, grants an application specific permissions, and accesses a second application without entering credentials again while the central session remains valid.

Credential sprawl creates repeated passwords and inconsistent account lifecycle handling. Duplicated authentication logic increases maintenance overhead. Fragmented login screens obscure which service handles credentials. JSF SSO centralizes credentials, consent, token issuance, and revocation while keeping each application's protected resources independent.

## Users and responsibilities

| Audience | Needs | Product behavior |
| --- | --- | --- |
| End user | One account, clear consent, predictable logout | Register and sign in at the IdP; approve or deny each application; view profile |
| Client developer | Integrate an application without handling user passwords | Register a confidential client; copy a one-time secret; configure exact callback URIs |
| System administrator | Operate keys, users, and clients securely | Configure database and keys; disable accounts or clients; review redacted operational events |

The client named `admin-dashboard` is a second SSO demonstration application. Its name does not confer system administrator privileges. Administrative actions require an explicit IdP role check.

## Scope and acceptance criteria

| ID | Requirement | Acceptance evidence |
| --- | --- | --- |
| P01 | Register with email, display name, and password | A unique account is persisted; only a BCrypt hash is stored |
| P02 | Central login and session | Correct credentials create a new session identifier; invalid credentials produce a generic error |
| P03 | Dynamic consent | The validated registered application name and requested scopes appear; deny returns `access_denied` with the original state |
| P04 | Authorization Code flow | A short-lived code can be exchanged exactly once by its registered client and callback URI |
| P05 | Signed protected access | Each application rejects missing, expired, forged, wrong-audience, and revoked JWTs before its controller |
| P06 | Refresh and revocation | Refresh rotates the token; reuse invalidates its family; revocation is effective on the next protected request |
| P07 | Client registry | Authenticated developers manage only their clients; secrets appear only at creation or rotation |
| P08 | Two-application SSO | After portal login, dashboard authorization requires consent but no second password entry |
| P09 | Clear logout | Local logout clears that client's session and revokes its token family; central logout ends the IdP session |
| P10 | Accessible presentation | All workflows work with a keyboard, show field errors, and adapt to a 360 px viewport |

## Boundaries

- Exactly three executable Maven modules: `idp-server`, `client-portal`, and `admin-dashboard`.
- Java 21, Spring Boot 3.5.16, Jakarta Servlet filters, Spring MVC, Spring Security, JPA/Hibernate, and Supabase PostgreSQL.
- HTML5, CSS3, and vanilla JavaScript only. All frontend assets are served by their owning application.
- Confidential clients use a backend code exchange. User passwords never enter either client application.
- This project implements OAuth 2.0 authorization with a profile API. It does not claim OpenID Connect compatibility or issue ID tokens.
- Password recovery, email verification, MFA, social login, organization tenancy, clustered sessions, and automatic global logout propagation are outside this delivery.

## Security and operational expectations

Use RS256 (RSA with SHA-256) for JWTs, BCrypt for passwords and client secrets, and a cryptographically secure generator for opaque credentials. Use HTTPS outside the loopback development environment. Keep secrets, key material, database files, and downloaded runtime files out of Git. Never expose tokens in URLs or logs.

An IdP outage must deny protected client access when revocation status cannot be checked. The demonstration favors immediate revocation over offline availability. Document this tradeoff in the final README.

## Delivery gate

Milestone 0 establishes all eight specification documents before any Java or Maven POM. Milestones 1 through 5 require their own tracker update, verification evidence, commit, and push. A milestone is not complete until its required checks and publication succeed. See `ImplementationPlan.md` and `Tracker.md`.
