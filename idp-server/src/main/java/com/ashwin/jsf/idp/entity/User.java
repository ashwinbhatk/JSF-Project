package com.ashwin.jsf.idp.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "users",
        uniqueConstraints = {
            @UniqueConstraint(name = "uq_users_subject", columnNames = {"subject_id"}),
            @UniqueConstraint(name = "uq_users_email", columnNames = {"email"})
        },
        indexes = {
            @Index(name = "idx_users_status", columnList = "status")
        })
public class User {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false, columnDefinition = "BIGINT")
    private Long id;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "subject_id", nullable = false, columnDefinition = "CHAR(36) CHARACTER SET ascii COLLATE ascii_bin")
    private String subjectId = UUID.randomUUID().toString();

    @Column(name = "email", nullable = false, columnDefinition = "VARCHAR(254)")
    private String email;

    @Column(name = "display_name", nullable = false, columnDefinition = "VARCHAR(100)")
    private String displayName;

    @Column(name = "password_hash", nullable = false, columnDefinition = "VARCHAR(60) CHARACTER SET ascii COLLATE ascii_bin")
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "role", nullable = false, columnDefinition = "VARCHAR(16)")
    private UserRole role;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "status", nullable = false, columnDefinition = "VARCHAR(16)")
    private AccountStatus status;

    @JdbcTypeCode(SqlTypes.TIMESTAMP)
    @Column(name = "created_at", nullable = false, columnDefinition = "DATETIME(6)")
    private Instant createdAt;

    @JdbcTypeCode(SqlTypes.TIMESTAMP)
    @Column(name = "updated_at", nullable = false, columnDefinition = "DATETIME(6)")
    private Instant updatedAt;

    @Version
    @Column(name = "version", nullable = false, columnDefinition = "BIGINT")
    private Long version;

    public User() {
    }

    @PrePersist
    void initializeTimestamps() {
        createdAt = Instant.now();
        updatedAt = createdAt;
    }

    @PreUpdate
    void updateTimestamp() {
        updatedAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public String getSubjectId() {
        return subjectId;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getDisplayName() {
        return displayName;
    }

    public void setDisplayName(String displayName) {
        this.displayName = displayName;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    public UserRole getRole() {
        return role;
    }

    public void setRole(UserRole role) {
        this.role = role;
    }

    public AccountStatus getStatus() {
        return status;
    }

    public void setStatus(AccountStatus status) {
        this.status = status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public Long getVersion() {
        return version;
    }
}
