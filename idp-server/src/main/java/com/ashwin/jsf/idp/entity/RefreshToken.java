package com.ashwin.jsf.idp.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "refresh_tokens",
        uniqueConstraints = {
            @UniqueConstraint(name = "uq_refresh_hash", columnNames = {"token_hash"}),
            @UniqueConstraint(name = "uq_refresh_parent", columnNames = {"parent_token_id"})
        },
        indexes = {
            @Index(name = "idx_refresh_family", columnList = "family_id"),
            @Index(name = "idx_refresh_expiry", columnList = "expires_at")
        })
public class RefreshToken {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false, columnDefinition = "BIGINT")
    private Long id;

    @JdbcTypeCode(SqlTypes.VARBINARY)
    @Column(name = "token_hash", nullable = false, columnDefinition = "BYTEA")
    private byte[] tokenHash;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "family_id", nullable = false, foreignKey = @ForeignKey(name = "fk_refresh_family"))
    private TokenFamily family;

    @ManyToOne(fetch = FetchType.LAZY, optional = true)
    @JoinColumn(name = "parent_token_id", nullable = true, foreignKey = @ForeignKey(name = "fk_refresh_parent"))
    private RefreshToken parentToken;

    @JdbcTypeCode(SqlTypes.TIMESTAMP_UTC)
    @Column(name = "issued_at", nullable = false, columnDefinition = "TIMESTAMPTZ(6)")
    private Instant issuedAt;

    @JdbcTypeCode(SqlTypes.TIMESTAMP_UTC)
    @Column(name = "expires_at", nullable = false, columnDefinition = "TIMESTAMPTZ(6)")
    private Instant expiresAt;

    @JdbcTypeCode(SqlTypes.TIMESTAMP_UTC)
    @Column(name = "consumed_at", nullable = true, columnDefinition = "TIMESTAMPTZ(6)")
    private Instant consumedAt;

    @JdbcTypeCode(SqlTypes.TIMESTAMP_UTC)
    @Column(name = "revoked_at", nullable = true, columnDefinition = "TIMESTAMPTZ(6)")
    private Instant revokedAt;

    @Version
    @Column(name = "version", nullable = false, columnDefinition = "BIGINT")
    private Long version;

    public RefreshToken() {
    }

    public Long getId() {
        return id;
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

    public RefreshToken getParentToken() {
        return parentToken;
    }

    public void setParentToken(RefreshToken parentToken) {
        this.parentToken = parentToken;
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
