# JSF SSO Database Schema

## Conventions

Database: `jsf_sso`, character set `utf8mb4`, collation `utf8mb4_unicode_ci`. All tables use InnoDB and explicit foreign keys. Application-managed timestamps use UTC `DATETIME(6)`. Numeric surrogate keys are signed `BIGINT` for direct Java `Long` mapping. Random public IDs use ASCII binary collation. Digests are raw SHA-256 `BINARY(32)`, not hex strings. Every foreign key uses `ON DELETE RESTRICT ON UPDATE RESTRICT`; lifecycle actions disable or revoke rows instead of cascading deletion.

Required columns are `NOT NULL` unless explicitly marked nullable. `id` primary keys are `AUTO_INCREMENT`; all other IDs are application-generated. `created_at` and `updated_at` are supplied by application lifecycle callbacks, with no database default. `version` is JPA `@Version`, starts at zero, and supports optimistic locking. Security-critical code and refresh transitions additionally use pessimistic row locking in transactions.

Only the IdP connects to MySQL. Clients do not receive database credentials or read token tables directly. All serialized secrets and hashes are omitted from controller DTOs.

## `users`

| Column | MySQL type | Constraint or meaning |
| --- | --- | --- |
| `id` | `BIGINT` | Primary key |
| `subject_id` | `CHAR(36) CHARACTER SET ascii COLLATE ascii_bin` | Unique public UUID used as JWT subject |
| `email` | `VARCHAR(254)` | Unique normalized lowercase email |
| `display_name` | `VARCHAR(100)` | User-visible name |
| `password_hash` | `VARCHAR(60) CHARACTER SET ascii COLLATE ascii_bin` | BCrypt hash, never plaintext |
| `role` | `VARCHAR(16)` | Check in `USER`, `ADMIN`; registration always USER |
| `status` | `VARCHAR(16)` | Check in `ACTIVE`, `DISABLED` |
| `created_at` | `DATETIME(6)` | Creation time |
| `updated_at` | `DATETIME(6)` | Last profile update |
| `version` | `BIGINT` | Optimistic lock |

Constraints: `pk_users(id)`, `uq_users_subject(subject_id)`, `uq_users_email(email)`. Index `idx_users_status(status)`. Password length is validated before BCrypt; no silent truncation.

## `client_applications`

| Column | MySQL type | Constraint or meaning |
| --- | --- | --- |
| `id` | `BIGINT` | Primary key |
| `client_id` | `CHAR(36) CHARACTER SET ascii COLLATE ascii_bin` | Unique externally presented ID |
| `owner_user_id` | `BIGINT` | FK to `users.id` |
| `name` | `VARCHAR(100)` | Registered display name |
| `secret_hash` | `VARCHAR(60) CHARACTER SET ascii COLLATE ascii_bin` | BCrypt hash of random client secret |
| `status` | `VARCHAR(16)` | Check in `ACTIVE`, `DISABLED` |
| `created_at` | `DATETIME(6)` | Creation time |
| `updated_at` | `DATETIME(6)` | Last registry update |
| `version` | `BIGINT` | Optimistic lock |

Constraints: `pk_client_applications(id)`, `uq_clients_client_id(client_id)`, `fk_clients_owner(owner_user_id)`. Index `idx_clients_owner_status(owner_user_id,status)`. One plaintext secret is returned at creation or rotation, then discarded.

## `client_redirect_uris`

| Column | MySQL type | Constraint or meaning |
| --- | --- | --- |
| `id` | `BIGINT` | Primary key |
| `client_application_id` | `BIGINT` | FK to `client_applications.id` |
| `redirect_uri` | `VARCHAR(512) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin` | Exact allowed URI |

Constraints: `pk_client_redirect_uris(id)`, `fk_redirects_client(client_application_id)`, `uq_redirects_client_uri(client_application_id,redirect_uri)`. The composite index fits the InnoDB 3072-byte index budget. API validation caps callbacks at 512 characters. Store one URI per row, not comma-separated values. Exact matching is also performed in Java; no case folding or path normalization during authorization.

## `client_scopes`

| Column | MySQL type | Constraint or meaning |
| --- | --- | --- |
| `client_application_id` | `BIGINT` | FK to `client_applications.id` |
| `scope` | `VARCHAR(32) CHARACTER SET ascii COLLATE ascii_bin` | Check in `profile`, `email` |

Constraints: composite primary key `pk_client_scopes(client_application_id,scope)`, `fk_scopes_client(client_application_id)`. These rows represent permitted scopes, not user consent. Service validation requires `profile` whenever `email` is permitted or requested.

## `consent_decisions`

| Column | MySQL type | Constraint or meaning |
| --- | --- | --- |
| `id` | `BIGINT` | Primary key |
| `request_id` | `CHAR(36) CHARACTER SET ascii COLLATE ascii_bin` | Unique pending-request identifier |
| `user_id` | `BIGINT` | FK to `users.id` |
| `client_application_id` | `BIGINT` | FK to `client_applications.id` |
| `scopes` | `VARCHAR(255) CHARACTER SET ascii COLLATE ascii_bin` | Canonical sorted scope snapshot |
| `decision` | `VARCHAR(16)` | Check in `APPROVED`, `DENIED` |
| `decided_at` | `DATETIME(6)` | Consent time |

Constraints: `pk_consent_decisions(id)`, `uq_consent_request(request_id)`, `fk_consent_user(user_id)`, `fk_consent_client(client_application_id)`. Index `idx_consent_user_client_time(user_id,client_application_id,decided_at)`. Consent is recorded for audit and is not automatically reused to bypass later consent screens.

## `authorization_codes`

| Column | MySQL type | Constraint or meaning |
| --- | --- | --- |
| `id` | `BIGINT` | Primary key |
| `code_hash` | `BINARY(32)` | Unique SHA-256 digest of random code |
| `user_id` | `BIGINT` | FK to `users.id` |
| `client_application_id` | `BIGINT` | FK to `client_applications.id` |
| `consent_decision_id` | `BIGINT` | Unique FK to `consent_decisions.id` |
| `redirect_uri` | `VARCHAR(512) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin` | Immutable approved callback snapshot |
| `scopes` | `VARCHAR(255) CHARACTER SET ascii COLLATE ascii_bin` | Immutable approved scope snapshot |
| `code_challenge` | `CHAR(43) CHARACTER SET ascii COLLATE ascii_bin` | S256 PKCE challenge; method fixed by protocol |
| `issued_at` | `DATETIME(6)` | Creation time |
| `expires_at` | `DATETIME(6)` | Issued time plus 60 seconds |
| `consumed_at` | `DATETIME(6)` | Nullable; non-null after successful exchange |
| `version` | `BIGINT` | Optimistic lock |

Constraints: `pk_authorization_codes(id)`, `uq_codes_hash(code_hash)`, `uq_codes_consent(consent_decision_id)`, `fk_codes_user(user_id)`, `fk_codes_client(client_application_id)`, `fk_codes_consent(consent_decision_id)`, check `expires_at > issued_at`. Indexes `idx_codes_expiry(expires_at)`, `idx_codes_client_user(client_application_id,user_id)`.

Consent user and client must match the code's user and client, enforced inside the issuing service transaction. Lock the code row by hash before checking `consumed_at` and expiry. Validate client, URI, verifier, active account, and active client before consuming it. A failed check must never issue tokens. OAuth state is client/session correlation data and is not stored in this table.

## `token_families`

| Column | MySQL type | Constraint or meaning |
| --- | --- | --- |
| `id` | `CHAR(36) CHARACTER SET ascii COLLATE ascii_bin` | Primary key UUID |
| `user_id` | `BIGINT` | FK to `users.id` |
| `client_application_id` | `BIGINT` | FK to `client_applications.id` |
| `scopes` | `VARCHAR(255) CHARACTER SET ascii COLLATE ascii_bin` | Immutable approved scope snapshot |
| `created_at` | `DATETIME(6)` | Initial grant issuance |
| `expires_at` | `DATETIME(6)` | Fixed seven-day expiry |
| `revoked_at` | `DATETIME(6)` | Nullable; entire grant revoked |
| `version` | `BIGINT` | Optimistic lock |

Constraints: `pk_token_families(id)`, `fk_families_user(user_id)`, `fk_families_client(client_application_id)`, check `expires_at > created_at`. Indexes `idx_families_user_client(user_id,client_application_id)`, `idx_families_client(client_application_id)`, `idx_families_expiry(expires_at)`. Lock the family before any refresh row to ensure consistent lock ordering across refresh and revocation.

## `refresh_tokens`

| Column | MySQL type | Constraint or meaning |
| --- | --- | --- |
| `id` | `BIGINT` | Primary key |
| `token_hash` | `BINARY(32)` | Unique SHA-256 digest |
| `family_id` | `CHAR(36) CHARACTER SET ascii COLLATE ascii_bin` | FK to `token_families.id` |
| `parent_token_id` | `BIGINT` | Nullable unique FK to `refresh_tokens.id` |
| `issued_at` | `DATETIME(6)` | Issuance time |
| `expires_at` | `DATETIME(6)` | Same as family expiry |
| `consumed_at` | `DATETIME(6)` | Nullable; set when rotated |
| `revoked_at` | `DATETIME(6)` | Nullable; directly revoked |
| `version` | `BIGINT` | Optimistic lock |

Constraints: `pk_refresh_tokens(id)`, `uq_refresh_hash(token_hash)`, `uq_refresh_parent(parent_token_id)`, `fk_refresh_family(family_id)`, `fk_refresh_parent(parent_token_id)`, check `expires_at > issued_at`. Indexes `idx_refresh_family(family_id)`, `idx_refresh_expiry(expires_at)`. Unique parent permits at most one successor for each token; multiple initial grants can have null parents. Require parent and child to have the same family in the service. Retain consumed token digests until family expiry so reuse remains detectable.

## `signing_keys`

| Column | MySQL type | Constraint or meaning |
| --- | --- | --- |
| `id` | `BIGINT` | Primary key |
| `kid` | `CHAR(36) CHARACTER SET ascii COLLATE ascii_bin` | Unique public key identifier |
| `algorithm` | `VARCHAR(16)` | Check equals `RS256` |
| `public_key_der` | `BLOB` | X.509-encoded RSA public key |
| `private_key_ciphertext` | `BLOB` | Nullable after retirement; encrypted PKCS#8 key plus GCM tag |
| `encryption_iv` | `BINARY(12)` | Nullable after retirement; fresh AES-GCM IV |
| `encryption_key_version` | `VARCHAR(32)` | Reference to external encryption-secret version |
| `status` | `VARCHAR(16)` | Check in `ACTIVE`, `VERIFY_ONLY`, `RETIRED` |
| `active_slot` | `TINYINT` | Nullable unique; value 1 only for active key |
| `created_at` | `DATETIME(6)` | Creation time |
| `activated_at` | `DATETIME(6)` | Nullable before activation |
| `retired_at` | `DATETIME(6)` | Nullable before retirement |
| `version` | `BIGINT` | Optimistic lock |

Constraints: `pk_signing_keys(id)`, `uq_keys_kid(kid)`, `uq_keys_active(active_slot)`. Check `(status = 'ACTIVE' AND active_slot IS NOT NULL AND active_slot = 1 AND private_key_ciphertext IS NOT NULL AND encryption_iv IS NOT NULL) OR (status <> 'ACTIVE' AND active_slot IS NULL)`. Index `idx_keys_status(status)`. A unique nullable slot permits exactly one active row at most. Bootstrap and rotation must still guarantee an active key exists before serving token requests. Neither the encryption secret nor plaintext private key is stored in this table.

## `access_tokens`

| Column | MySQL type | Constraint or meaning |
| --- | --- | --- |
| `id` | `BIGINT` | Primary key |
| `jti` | `CHAR(36) CHARACTER SET ascii COLLATE ascii_bin` | Unique JWT identifier |
| `token_hash` | `BINARY(32)` | Unique SHA-256 digest of serialized JWT |
| `family_id` | `CHAR(36) CHARACTER SET ascii COLLATE ascii_bin` | FK to `token_families.id` |
| `signing_key_id` | `BIGINT` | FK to `signing_keys.id` |
| `issued_at` | `DATETIME(6)` | Issuance time |
| `expires_at` | `DATETIME(6)` | No more than five minutes after issuance or family expiry |
| `revoked_at` | `DATETIME(6)` | Nullable; individual token revocation |
| `version` | `BIGINT` | Optimistic lock |

Constraints: `pk_access_tokens(id)`, `uq_access_jti(jti)`, `uq_access_hash(token_hash)`, `fk_access_family(family_id)`, `fk_access_key(signing_key_id)`, check `expires_at > issued_at`. Indexes `idx_access_family(family_id)`, `idx_access_key(signing_key_id)`, `idx_access_expiry(expires_at)`. Raw access JWTs are not persisted. User, client audience, and scope are derived from the immutable family and must match the validated JWT claims.

## Relationships and lifecycle

| Parent | Child | Cardinality |
| --- | --- | --- |
| User | Owned client applications | One to many |
| Client application | Redirect URIs and allowed scopes | One to many |
| User and client | Consent decisions | Each one to many |
| Approved consent decision | Authorization code | One to zero or one |
| User and client | Token families | Each one to many |
| Token family | Refresh tokens and access tokens | One to many |
| Refresh token | Rotated successor | One to zero or one |
| Signing key | Access token metadata | One to many |

Client disable and user disable revoke related families inside transactions. Runtime validation also checks current status, so incomplete cleanup cannot grant access. Pending OAuth requests and browser login sessions live in application memory and expire on process restart. They are not database entities in this single-instance deployment.

Retain expired metadata long enough for replay checks and operational review. Cleanup runs in dependency order: expired access rows, expired refresh chains from children to parents, expired families, expired codes, then eligible consent records. Never delete rows referenced by live grants. Retired signing keys may be removed only after dependent access rows are gone.

## Migration and verification

The first migration creates these ten tables in dependency order, including every check, unique constraint, and index listed here. Hibernate maps identical names and validates the schema at startup. Migration execution is explicit and versioned in the repository; no new migration framework is required. Further migrations must preserve existing user and token records and be accompanied by schema documentation updates.

Verify against MySQL 8.4.6: duplicate email/client/code/token constraints; foreign-key failures; exact URI comparison; one active key; concurrent code exchange; concurrent refresh with reuse detection; family revocation; and UTC expiry boundaries. Never mark MySQL verification complete based only on generated DDL or an in-memory database.
