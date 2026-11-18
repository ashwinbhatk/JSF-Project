package com.ashwin.jsf.idp.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "signing_keys",
        uniqueConstraints = {
            @UniqueConstraint(name = "uq_keys_kid", columnNames = {"kid"}),
            @UniqueConstraint(name = "uq_keys_active", columnNames = {"active_slot"})
        },
        indexes = {
            @Index(name = "idx_keys_status", columnList = "status")
        })
public class SigningKey {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false, columnDefinition = "BIGINT")
    private Long id;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "kid", nullable = false, columnDefinition = "CHAR(36)")
    private String kid = UUID.randomUUID().toString();

    @Column(name = "algorithm", nullable = false, columnDefinition = "VARCHAR(16)")
    private String algorithm;

    @JdbcTypeCode(SqlTypes.VARBINARY)
    @Column(name = "public_key_der", nullable = false, columnDefinition = "BYTEA")
    private byte[] publicKeyDer;

    @JdbcTypeCode(SqlTypes.VARBINARY)
    @Column(name = "private_key_ciphertext", nullable = true, columnDefinition = "BYTEA")
    private byte[] privateKeyCiphertext;

    @JdbcTypeCode(SqlTypes.VARBINARY)
    @Column(name = "encryption_iv", nullable = true, columnDefinition = "BYTEA")
    private byte[] encryptionIv;

    @Column(name = "encryption_key_version", nullable = false, columnDefinition = "VARCHAR(32)")
    private String encryptionKeyVersion;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "status", nullable = false, columnDefinition = "VARCHAR(16)")
    private SigningKeyStatus status;

    @Column(name = "active_slot", nullable = true, columnDefinition = "BOOLEAN")
    private Boolean activeSlot;

    @JdbcTypeCode(SqlTypes.TIMESTAMP_UTC)
    @Column(name = "created_at", nullable = false, columnDefinition = "TIMESTAMPTZ(6)")
    private Instant createdAt;

    @JdbcTypeCode(SqlTypes.TIMESTAMP_UTC)
    @Column(name = "activated_at", nullable = true, columnDefinition = "TIMESTAMPTZ(6)")
    private Instant activatedAt;

    @JdbcTypeCode(SqlTypes.TIMESTAMP_UTC)
    @Column(name = "retired_at", nullable = true, columnDefinition = "TIMESTAMPTZ(6)")
    private Instant retiredAt;

    @Version
    @Column(name = "version", nullable = false, columnDefinition = "BIGINT")
    private Long version;

    public SigningKey() {
    }

    @PrePersist
    void initializeTimestamps() {
        createdAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public String getKid() {
        return kid;
    }

    public String getAlgorithm() {
        return algorithm;
    }

    public void setAlgorithm(String algorithm) {
        this.algorithm = algorithm;
    }

    public byte[] getPublicKeyDer() {
        return publicKeyDer == null ? null : publicKeyDer.clone();
    }

    public void setPublicKeyDer(byte[] publicKeyDer) {
        this.publicKeyDer = publicKeyDer == null ? null : publicKeyDer.clone();
    }

    public byte[] getPrivateKeyCiphertext() {
        return privateKeyCiphertext == null ? null : privateKeyCiphertext.clone();
    }

    public void setPrivateKeyCiphertext(byte[] privateKeyCiphertext) {
        this.privateKeyCiphertext = privateKeyCiphertext == null ? null : privateKeyCiphertext.clone();
    }

    public byte[] getEncryptionIv() {
        return encryptionIv == null ? null : encryptionIv.clone();
    }

    public void setEncryptionIv(byte[] encryptionIv) {
        this.encryptionIv = encryptionIv == null ? null : encryptionIv.clone();
    }

    public String getEncryptionKeyVersion() {
        return encryptionKeyVersion;
    }

    public void setEncryptionKeyVersion(String encryptionKeyVersion) {
        this.encryptionKeyVersion = encryptionKeyVersion;
    }

    public SigningKeyStatus getStatus() {
        return status;
    }

    public void setStatus(SigningKeyStatus status) {
        this.status = status;
    }

    public Boolean getActiveSlot() {
        return activeSlot;
    }

    public void setActiveSlot(Boolean activeSlot) {
        this.activeSlot = activeSlot;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getActivatedAt() {
        return activatedAt;
    }

    public void setActivatedAt(Instant activatedAt) {
        this.activatedAt = activatedAt;
    }

    public Instant getRetiredAt() {
        return retiredAt;
    }

    public void setRetiredAt(Instant retiredAt) {
        this.retiredAt = retiredAt;
    }

    public Long getVersion() {
        return version;
    }
}
