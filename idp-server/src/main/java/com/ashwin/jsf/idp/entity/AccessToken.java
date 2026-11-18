package com.ashwin.jsf.idp.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "access_tokens",
        uniqueConstraints = {
            @UniqueConstraint(name = "uq_access_jti", columnNames = {"jti"}),
            @UniqueConstraint(name = "uq_access_hash", columnNames = {"token_hash"})
        },
        indexes = {
            @Index(name = "idx_access_family", columnList = "family_id"),
            @Index(name = "idx_access_key", columnList = "signing_key_id"),
            @Index(name = "idx_access_expiry", columnList = "expires_at")
        })
public class AccessToken {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false, columnDefinition = "BIGINT")
    private Long id;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "jti", nullable = false, columnDefinition = "CHAR(36) CHARACTER SET ascii COLLATE ascii_bin")
    private String jti;

    @JdbcTypeCode(SqlTypes.BINARY)
    @Column(name = "token_hash", nullable = false, columnDefinition = "BINARY(32)")
    private byte[] tokenHash;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "family_id", nullable = false, foreignKey = @ForeignKey(name = "fk_access_family"))
    private TokenFamily family;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "signing_key_id", nullable = false, foreignKey = @ForeignKey(name = "fk_access_key"))
    private SigningKey signingKey;

    @JdbcTypeCode(SqlTypes.TIMESTAMP)
    @Column(name = "issued_at", nullable = false, columnDefinition = "DATETIME(6)")
    private Instant issuedAt;

    @JdbcTypeCode(SqlTypes.TIMESTAMP)
    @Column(name = "expires_at", nullable = false, columnDefinition = "DATETIME(6)")
    private Instant expiresAt;

    @JdbcTypeCode(SqlTypes.TIMESTAMP)
    @Column(name = "revoked_at", nullable = true, columnDefinition = "DATETIME(6)")
    private Instant revokedAt;

    @Version
    @Column(name = "version", nullable = false, columnDefinition = "BIGINT")
    private Long version;

    public AccessToken() {
    }

    public Long getId() {
        return id;
    }

    public String getJti() {
        return jti;
    }

    public void setJti(String jti) {
        this.jti = jti;
    }

    public byte[] getTokenHash() {
        return tokenHash == null ? null : tokenHash.clone();
    }

    public void setTokenHash(byte[] tokenHash) {
        this.tokenHash = tokenHash == null ? null : tokenHash.clone();
    }

    public TokenFamily getFamily() {
        return family;
    }

    public void setFamily(TokenFamily family) {
        this.family = family;
    }

    public SigningKey getSigningKey() {
        return signingKey;
    }

    public void setSigningKey(SigningKey signingKey) {
        this.signingKey = signingKey;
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

    public Instant getRevokedAt() {
        return revokedAt;
    }

    public void setRevokedAt(Instant revokedAt) {
        this.revokedAt = revokedAt;
    }

    public Long getVersion() {
        return version;
    }
}
