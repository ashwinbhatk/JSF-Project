package com.ashwin.jsf.idp.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "consent_decisions",
        uniqueConstraints = {
            @UniqueConstraint(name = "uq_consent_request", columnNames = {"request_id"})
        },
        indexes = {
            @Index(name = "idx_consent_user_client_time", columnList = "user_id,client_application_id,decided_at")
        })
public class ConsentDecision {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false, columnDefinition = "BIGINT")
    private Long id;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "request_id", nullable = false, columnDefinition = "CHAR(36) CHARACTER SET ascii COLLATE ascii_bin")
    private String requestId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, foreignKey = @ForeignKey(name = "fk_consent_user"))
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "client_application_id", nullable = false, foreignKey = @ForeignKey(name = "fk_consent_client"))
    private ClientApplication client;

    @Column(name = "scopes", nullable = false, columnDefinition = "VARCHAR(255) CHARACTER SET ascii COLLATE ascii_bin")
    private String scopes;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "decision", nullable = false, columnDefinition = "VARCHAR(16)")
    private ConsentDecisionType decision;

    @JdbcTypeCode(SqlTypes.TIMESTAMP)
    @Column(name = "decided_at", nullable = false, columnDefinition = "DATETIME(6)")
    private Instant decidedAt;

    public ConsentDecision() {
    }

    public Long getId() {
        return id;
    }

    public String getRequestId() {
        return requestId;
    }

    public void setRequestId(String requestId) {
        this.requestId = requestId;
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

    public String getScopes() {
        return scopes;
    }

    public void setScopes(String scopes) {
        this.scopes = scopes;
    }

    public ConsentDecisionType getDecision() {
        return decision;
    }

    public void setDecision(ConsentDecisionType decision) {
        this.decision = decision;
    }

    public Instant getDecidedAt() {
        return decidedAt;
    }

    public void setDecidedAt(Instant decidedAt) {
        this.decidedAt = decidedAt;
    }
}
