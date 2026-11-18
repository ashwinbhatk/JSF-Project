-- Apply once to an empty jsf_sso schema. DDL commits implicitly in MySQL.
SET NAMES utf8mb4 COLLATE utf8mb4_unicode_ci;
SET time_zone = '+00:00';

CREATE TABLE users (
    id BIGINT NOT NULL AUTO_INCREMENT,
    subject_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    email VARCHAR(254) NOT NULL,
    display_name VARCHAR(100) NOT NULL,
    password_hash VARCHAR(60) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    role VARCHAR(16) NOT NULL,
    status VARCHAR(16) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    version BIGINT NOT NULL,
    CONSTRAINT pk_users PRIMARY KEY (id),
    CONSTRAINT uq_users_subject UNIQUE (subject_id),
    CONSTRAINT uq_users_email UNIQUE (email),
    CONSTRAINT ck_users_role CHECK (role IN ('USER','ADMIN')),
    CONSTRAINT ck_users_status CHECK (status IN ('ACTIVE','DISABLED')),
    INDEX idx_users_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE client_applications (
    id BIGINT NOT NULL AUTO_INCREMENT,
    client_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    owner_user_id BIGINT NOT NULL,
    name VARCHAR(100) NOT NULL,
    secret_hash VARCHAR(60) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    status VARCHAR(16) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    version BIGINT NOT NULL,
    CONSTRAINT pk_client_applications PRIMARY KEY (id),
    CONSTRAINT uq_clients_client_id UNIQUE (client_id),
    CONSTRAINT fk_clients_owner FOREIGN KEY (owner_user_id) REFERENCES users(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT ck_clients_status CHECK (status IN ('ACTIVE','DISABLED')),
    INDEX idx_clients_owner_status (owner_user_id,status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE client_redirect_uris (
    id BIGINT NOT NULL AUTO_INCREMENT,
    client_application_id BIGINT NOT NULL,
    redirect_uri VARCHAR(512) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL,
    CONSTRAINT pk_client_redirect_uris PRIMARY KEY (id),
    CONSTRAINT uq_redirects_client_uri UNIQUE (client_application_id,redirect_uri),
    CONSTRAINT fk_redirects_client FOREIGN KEY (client_application_id) REFERENCES client_applications(id) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE client_scopes (
    client_application_id BIGINT NOT NULL,
    scope VARCHAR(32) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    CONSTRAINT pk_client_scopes PRIMARY KEY (client_application_id,scope),
    CONSTRAINT fk_scopes_client FOREIGN KEY (client_application_id) REFERENCES client_applications(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT ck_scopes_value CHECK (scope IN ('profile','email'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE consent_decisions (
    id BIGINT NOT NULL AUTO_INCREMENT,
    request_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    user_id BIGINT NOT NULL,
    client_application_id BIGINT NOT NULL,
    scopes VARCHAR(255) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    decision VARCHAR(16) NOT NULL,
    decided_at DATETIME(6) NOT NULL,
    CONSTRAINT pk_consent_decisions PRIMARY KEY (id),
    CONSTRAINT uq_consent_request UNIQUE (request_id),
    CONSTRAINT fk_consent_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_consent_client FOREIGN KEY (client_application_id) REFERENCES client_applications(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT ck_consent_decision CHECK (decision IN ('APPROVED','DENIED')),
    INDEX idx_consent_user_client_time (user_id,client_application_id,decided_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE authorization_codes (
    id BIGINT NOT NULL AUTO_INCREMENT,
    code_hash BINARY(32) NOT NULL,
    user_id BIGINT NOT NULL,
    client_application_id BIGINT NOT NULL,
    consent_decision_id BIGINT NOT NULL,
    redirect_uri VARCHAR(512) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL,
    scopes VARCHAR(255) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    code_challenge CHAR(43) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    issued_at DATETIME(6) NOT NULL,
    expires_at DATETIME(6) NOT NULL,
    consumed_at DATETIME(6) NULL,
    version BIGINT NOT NULL,
    CONSTRAINT pk_authorization_codes PRIMARY KEY (id),
    CONSTRAINT uq_codes_hash UNIQUE (code_hash),
    CONSTRAINT uq_codes_consent UNIQUE (consent_decision_id),
    CONSTRAINT fk_codes_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_codes_client FOREIGN KEY (client_application_id) REFERENCES client_applications(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_codes_consent FOREIGN KEY (consent_decision_id) REFERENCES consent_decisions(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT ck_codes_expiry CHECK (expires_at > issued_at),
    INDEX idx_codes_expiry (expires_at),
    INDEX idx_codes_client_user (client_application_id,user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE token_families (
    id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    user_id BIGINT NOT NULL,
    client_application_id BIGINT NOT NULL,
    scopes VARCHAR(255) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    created_at DATETIME(6) NOT NULL,
    expires_at DATETIME(6) NOT NULL,
    revoked_at DATETIME(6) NULL,
    version BIGINT NOT NULL,
    CONSTRAINT pk_token_families PRIMARY KEY (id),
    CONSTRAINT fk_families_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_families_client FOREIGN KEY (client_application_id) REFERENCES client_applications(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT ck_families_expiry CHECK (expires_at > created_at),
    INDEX idx_families_user_client (user_id,client_application_id),
    INDEX idx_families_client (client_application_id),
    INDEX idx_families_expiry (expires_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE refresh_tokens (
    id BIGINT NOT NULL AUTO_INCREMENT,
    token_hash BINARY(32) NOT NULL,
    family_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    parent_token_id BIGINT NULL,
    issued_at DATETIME(6) NOT NULL,
    expires_at DATETIME(6) NOT NULL,
    consumed_at DATETIME(6) NULL,
    revoked_at DATETIME(6) NULL,
    version BIGINT NOT NULL,
    CONSTRAINT pk_refresh_tokens PRIMARY KEY (id),
    CONSTRAINT uq_refresh_hash UNIQUE (token_hash),
    CONSTRAINT uq_refresh_parent UNIQUE (parent_token_id),
    CONSTRAINT fk_refresh_family FOREIGN KEY (family_id) REFERENCES token_families(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_refresh_parent FOREIGN KEY (parent_token_id) REFERENCES refresh_tokens(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT ck_refresh_expiry CHECK (expires_at > issued_at),
    INDEX idx_refresh_family (family_id),
    INDEX idx_refresh_expiry (expires_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE signing_keys (
    id BIGINT NOT NULL AUTO_INCREMENT,
    kid CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    algorithm VARCHAR(16) NOT NULL,
    public_key_der BLOB NOT NULL,
    private_key_ciphertext BLOB NULL,
    encryption_iv BINARY(12) NULL,
    encryption_key_version VARCHAR(32) NOT NULL,
    status VARCHAR(16) NOT NULL,
    active_slot TINYINT NULL,
    created_at DATETIME(6) NOT NULL,
    activated_at DATETIME(6) NULL,
    retired_at DATETIME(6) NULL,
    version BIGINT NOT NULL,
    CONSTRAINT pk_signing_keys PRIMARY KEY (id),
    CONSTRAINT uq_keys_kid UNIQUE (kid),
    CONSTRAINT uq_keys_active UNIQUE (active_slot),
    CONSTRAINT ck_keys_algorithm CHECK (algorithm = 'RS256'),
    CONSTRAINT ck_keys_status CHECK (status IN ('ACTIVE','VERIFY_ONLY','RETIRED')),
    CONSTRAINT ck_keys_active CHECK ((status = 'ACTIVE' AND active_slot IS NOT NULL AND active_slot = 1 AND private_key_ciphertext IS NOT NULL AND encryption_iv IS NOT NULL) OR (status <> 'ACTIVE' AND active_slot IS NULL)),
    INDEX idx_keys_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE access_tokens (
    id BIGINT NOT NULL AUTO_INCREMENT,
    jti CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    token_hash BINARY(32) NOT NULL,
    family_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    signing_key_id BIGINT NOT NULL,
    issued_at DATETIME(6) NOT NULL,
    expires_at DATETIME(6) NOT NULL,
    revoked_at DATETIME(6) NULL,
    version BIGINT NOT NULL,
    CONSTRAINT pk_access_tokens PRIMARY KEY (id),
    CONSTRAINT uq_access_jti UNIQUE (jti),
    CONSTRAINT uq_access_hash UNIQUE (token_hash),
    CONSTRAINT fk_access_family FOREIGN KEY (family_id) REFERENCES token_families(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_access_key FOREIGN KEY (signing_key_id) REFERENCES signing_keys(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT ck_access_expiry CHECK (expires_at > issued_at),
    INDEX idx_access_family (family_id),
    INDEX idx_access_key (signing_key_id),
    INDEX idx_access_expiry (expires_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
