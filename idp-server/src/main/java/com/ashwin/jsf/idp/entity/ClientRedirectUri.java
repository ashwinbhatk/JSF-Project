package com.ashwin.jsf.idp.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "client_redirect_uris",
        uniqueConstraints = {
            @UniqueConstraint(name = "uq_redirects_client_uri", columnNames = {"client_application_id", "redirect_uri"})
        })
public class ClientRedirectUri {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false, columnDefinition = "BIGINT")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "client_application_id", nullable = false, foreignKey = @ForeignKey(name = "fk_redirects_client"))
    private ClientApplication client;

    @Column(name = "redirect_uri", nullable = false, columnDefinition = "VARCHAR(512) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin")
    private String redirectUri;

    public ClientRedirectUri() {
    }

    public Long getId() {
        return id;
    }

    public ClientApplication getClient() {
        return client;
    }

    public void setClient(ClientApplication client) {
        this.client = client;
    }

    public String getRedirectUri() {
        return redirectUri;
    }

    public void setRedirectUri(String redirectUri) {
        this.redirectUri = redirectUri;
    }
}
