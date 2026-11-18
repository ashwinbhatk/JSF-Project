package com.ashwin.jsf.idp.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "authorization_codes",
        uniqueConstraints = {
            @UniqueConstraint(name = "uq_codes_hash", columnNames = {"code_hash"}),
            @UniqueConstraint(name = "uq_codes_consent", columnNames = {"consent_decision_id"})
        },
        indexes = {
            @Index(name = "idx_codes_expiry", columnList = "expires_at"),
            @Index(name = "idx_codes_client_user", columnList = "client_application_id,user_id")
        })
public class AuthorizationCode {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false, columnDefinition = "BIGINT")
    private Long id;

    @JdbcTypeCode(SqlTypes.BINARY)
    @Column(name = "code_hash", nullable = false, columnDefinition = "BINARY(32)")
    private byte[] codeHash;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, foreignKey = @ForeignKey(name = "fk_codes_user"))
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "client_application_id", nullable = false, foreignKey = @ForeignKey(name = "fk_codes_client"))
    private ClientApplication client;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "consent_decision_id", nullable = false, foreignKey = @ForeignKey(name = "fk_codes_consent"))
    private ConsentDecision consentDecision;

    @Column(name = "redirect_uri", nullable = false, columnDefinition = "VARCHAR(512) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin")
    private String redirectUri;

    @Column(name = "scopes", nullable = false, columnDefinition = "VARCHAR(255) CHARACTER SET ascii COLLATE ascii_bin")
    private String scopes;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "code_challenge", nullable = false, columnDefinition = "CHAR(43) CHARACTER SET ascii COLLATE ascii_bin")
    private String codeChallenge;

    @JdbcTypeCode(SqlTypes.TIMESTAMP)
    @Column(name = "issued_at", nullable = false, columnDefinition = "DATETIME(6)")
    private Instant issuedAt;

    @JdbcTypeCode(SqlTypes.TIMESTAMP)
    @Column(name = "expires_at", nullable = false, columnDefinition = "DATETIME(6)")
    private Instant expiresAt;

    @JdbcTypeCode(SqlTypes.TIMESTAMP)
    @Column(name = "consumed_at", nullable = true, columnDefinition = "DATETIME(6)")
    private Instant consumedAt;

    @Version
    @Column(name = "version", nullable = false, columnDefinition = "BIGINT")
    private Long version;

    public AuthorizationCode() {
    }

    public Long getId() {
        return id;
    }

    public byte[] getCodeHash() {
        return codeHash == null ? null : codeHash.clone();
    }

    public void setCodeHash(byte[] codeHash) {
        this.codeHash = codeHash == null ? null : codeHash.clone();
    }

    public User getUser() {
        return user;
    }

    public void setUser(User user) {
        this.user = user;
    }

    public ClientApplication getClient() {
        return client;
    }

    public void setClient(ClientApplication client) {
        this.client = client;
    }

    public ConsentDecision getConsentDecision() {
        return consentDecision;
    }

    public void setConsentDecision(ConsentDecision consentDecision) {
        this.consentDecision = consentDecision;
    }

    public String getRedirectUri() {
        return redirectUri;
    }

    public void setRedirectUri(String redirectUri) {
        this.redirectUri = redirectUri;
    }

    public String getScopes() {
        return scopes;
    }

    public void setScopes(String scopes) {
        this.scopes = scopes;
    }

    public String getCodeChallenge() {
        return codeChallenge;
    }

    public void setCodeChallenge(String codeChallenge) {
        this.codeChallenge = codeChallenge;
    }

    public Instant getIssuedAt() {
        return issuedAt;
    }

    public void setIssuedAt(Instant issuedAt) {
        this.issuedAt = issuedAt;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public void setExpiresAt(Instant expiresAt) {
        this.expiresAt = expiresAt;
    }

    public Instant getConsumedAt() {
        return consumedAt;
    }

    public void setConsumedAt(Instant consumedAt) {
        this.consumedAt = consumedAt;
    }

    public Long getVersion() {
        return version;
    }
}
